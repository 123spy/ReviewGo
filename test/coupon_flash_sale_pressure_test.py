#!/usr/bin/env python3
from __future__ import annotations

import argparse
import csv
import http.cookiejar
import json
import statistics
import threading
import time
from concurrent.futures import ThreadPoolExecutor, as_completed
from dataclasses import asdict, dataclass
from pathlib import Path
from typing import Any
from urllib import error as urllib_error, request


DEFAULT_BASE_URL = "http://127.0.0.1:8080"
DEFAULT_CONTEXT_PATH = "/api"
DEFAULT_USERS_CSV = "server/sql/data/users.csv"
DEFAULT_COUPON_ID = 1


@dataclass
class AccountSession:
    user_account: str
    cookie_header: str


@dataclass
class RequestResult:
    ok: bool
    elapsed_ms: float
    status_code: int
    response_code: int | None
    error: str | None
    user_account: str


@dataclass
class BenchmarkSummary:
    label: str
    coupon_id: int
    shop_id: int
    initial_stock: int
    final_stock: int
    initial_order_total: int
    final_order_total: int
    total_requests: int
    success_requests: int
    failed_requests: int
    avg_ms: float
    p50_ms: float
    p95_ms: float
    p99_ms: float
    max_ms: float
    min_ms: float
    throughput_rps: float
    duration_s: float


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="并发测试优惠券抢购接口，观察成功数、耗时和是否存在超卖。")
    parser.add_argument("--base-url", default=DEFAULT_BASE_URL)
    parser.add_argument("--context-path", default=DEFAULT_CONTEXT_PATH)
    parser.add_argument("--users-csv", default=DEFAULT_USERS_CSV)
    parser.add_argument("--coupon-id", type=int, default=DEFAULT_COUPON_ID)
    parser.add_argument("--concurrency", type=int, default=200)
    parser.add_argument("--requests", type=int, help="总请求数，不填时默认使用 当前库存 + 100")
    parser.add_argument("--extra-requests", type=int, default=100, help="未指定 --requests 时，在库存基础上额外多打多少请求")
    parser.add_argument("--max-users", type=int, default=500)
    parser.add_argument("--timeout", type=float, default=5.0)
    parser.add_argument("--label", default="coupon-flash-sale-baseline")
    parser.add_argument("--admin-account", default="admin")
    parser.add_argument("--admin-password", default="123456")
    parser.add_argument("--output-json")
    return parser.parse_args()


def build_url(base_url: str, context_path: str, path: str) -> str:
    return f"{base_url.rstrip('/')}{context_path}{path}"


def percentile(values: list[float], p: float) -> float:
    if not values:
        return 0.0
    if len(values) == 1:
        return values[0]
    values = sorted(values)
    index = (len(values) - 1) * p
    lower = int(index)
    upper = min(lower + 1, len(values) - 1)
    if lower == upper:
        return values[lower]
    ratio = index - lower
    return values[lower] + (values[upper] - values[lower]) * ratio


def login_and_get_cookie(base_url: str, context_path: str, account: str, password: str, timeout: float) -> str:
    login_url = build_url(base_url, context_path, "/user/login")
    cookie_jar = http.cookiejar.CookieJar()
    opener = request.build_opener(request.HTTPCookieProcessor(cookie_jar))
    payload = json.dumps({
        "userAccount": account,
        "userPassword": password,
    }).encode("utf-8")
    req = request.Request(
        login_url,
        data=payload,
        headers={"Content-Type": "application/json; charset=utf-8"},
        method="POST",
    )
    with opener.open(req, timeout=timeout) as response:
        result = json.loads(response.read().decode("utf-8"))

    if result.get("code") != 0:
        raise RuntimeError(f"登录失败: account={account} code={result.get('code')} message={result.get('message')}")

    cookie_header = "; ".join(f"{cookie.name}={cookie.value}" for cookie in cookie_jar)
    if not cookie_header:
        raise RuntimeError(f"登录成功但未获取到 session cookie: {account}")
    return cookie_header


def read_user_accounts(users_csv: str, max_users: int) -> list[tuple[str, str]]:
    path = Path(users_csv)
    if not path.exists():
        raise FileNotFoundError(f"找不到用户 CSV: {path}")

    accounts: list[tuple[str, str]] = []
    with path.open("r", encoding="utf-8-sig", newline="") as file:
        reader = csv.DictReader(file)
        for row in reader:
            if row.get("isDelete") not in (None, "", "0", 0):
                continue
            if row.get("userRole") != "user":
                continue
            user_account = (row.get("userAccount") or "").strip()
            user_password = (row.get("userPassword") or "").strip()
            if not user_account or not user_password:
                continue
            accounts.append((user_account, user_password))
            if len(accounts) >= max_users:
                break
    if not accounts:
        raise RuntimeError("没有从 users.csv 中读到可用普通用户账号")
    return accounts


def build_sessions(base_url: str, context_path: str, accounts: list[tuple[str, str]], timeout: float) -> list[AccountSession]:
    sessions: list[AccountSession] = []
    lock = threading.Lock()

    def worker(item: tuple[str, str]) -> None:
        try:
            cookie_header = login_and_get_cookie(base_url, context_path, item[0], item[1], timeout)
        except Exception:
            return
        with lock:
            sessions.append(AccountSession(user_account=item[0], cookie_header=cookie_header))

    with ThreadPoolExecutor(max_workers=min(50, max(4, len(accounts)))) as executor:
        futures = [executor.submit(worker, item) for item in accounts]
        for future in as_completed(futures):
            future.result()

    return sessions


def fetch_coupon_vo(base_url: str, context_path: str, coupon_id: int, timeout: float) -> dict[str, Any]:
    url = build_url(base_url, context_path, f"/coupon/get/vo?id={coupon_id}")
    with request.urlopen(url, timeout=timeout) as response:
        result = json.loads(response.read().decode("utf-8"))
    if result.get("code") != 0:
        raise RuntimeError(f"查询优惠券失败: code={result.get('code')} message={result.get('message')}")
    data = result.get("data") or {}
    if not data:
        raise RuntimeError("优惠券不存在或返回数据为空")
    return data


def fetch_coupon_order_total(base_url: str, context_path: str, admin_cookie: str, coupon_id: int, timeout: float) -> int:
    url = build_url(base_url, context_path, "/couponOrder/list/page")
    payload = json.dumps({
        "current": 1,
        "pageSize": 1,
        "couponId": coupon_id,
    }).encode("utf-8")
    req = request.Request(
        url,
        data=payload,
        headers={
            "Content-Type": "application/json; charset=utf-8",
            "Cookie": admin_cookie,
        },
        method="POST",
    )
    with request.urlopen(req, timeout=timeout) as response:
        result = json.loads(response.read().decode("utf-8"))
    if result.get("code") != 0:
        raise RuntimeError(f"查询订单总数失败: code={result.get('code')} message={result.get('message')}")
    data = result.get("data") or {}
    return int(data.get("total") or 0)


def submit_order(submit_url: str, coupon_id: int, shop_id: int, session: AccountSession, timeout: float) -> RequestResult:
    started = time.perf_counter()
    payload = json.dumps({
        "couponId": coupon_id,
        "shopId": shop_id,
    }).encode("utf-8")
    req = request.Request(
        submit_url,
        data=payload,
        headers={
            "Content-Type": "application/json; charset=utf-8",
            "Cookie": session.cookie_header,
        },
        method="POST",
    )
    try:
        with request.urlopen(req, timeout=timeout) as response:
            status_code = response.getcode()
            result = json.loads(response.read().decode("utf-8"))
        elapsed_ms = (time.perf_counter() - started) * 1000
        return RequestResult(
            ok=(status_code == 200 and result.get("code") == 0),
            elapsed_ms=elapsed_ms,
            status_code=status_code,
            response_code=result.get("code"),
            error=None if result.get("code") == 0 else result.get("message"),
            user_account=session.user_account,
        )
    except urllib_error.HTTPError as exc:
        elapsed_ms = (time.perf_counter() - started) * 1000
        try:
            result = json.loads(exc.read().decode("utf-8"))
            response_code = result.get("code")
            message = result.get("message")
        except Exception:
            response_code = None
            message = str(exc)
        return RequestResult(
            ok=False,
            elapsed_ms=elapsed_ms,
            status_code=exc.code,
            response_code=response_code,
            error=message,
            user_account=session.user_account,
        )
    except Exception as exc:
        elapsed_ms = (time.perf_counter() - started) * 1000
        return RequestResult(
            ok=False,
            elapsed_ms=elapsed_ms,
            status_code=0,
            response_code=None,
            error=str(exc),
            user_account=session.user_account,
        )


def run_benchmark(submit_url: str, coupon_id: int, shop_id: int, sessions: list[AccountSession], concurrency: int, timeout: float) -> tuple[list[RequestResult], float]:
    results: list[RequestResult] = []
    lock = threading.Lock()
    started = time.perf_counter()

    with ThreadPoolExecutor(max_workers=concurrency) as executor:
        futures = [executor.submit(submit_order, submit_url, coupon_id, shop_id, session, timeout) for session in sessions]
        for future in as_completed(futures):
            result = future.result()
            with lock:
                results.append(result)

    duration_s = time.perf_counter() - started
    return results, duration_s


def summarize(
    label: str,
    coupon_id: int,
    shop_id: int,
    initial_stock: int,
    final_stock: int,
    initial_order_total: int,
    final_order_total: int,
    results: list[RequestResult],
    duration_s: float,
) -> BenchmarkSummary:
    elapsed_values = [item.elapsed_ms for item in results]
    success_requests = sum(1 for item in results if item.ok)
    failed_requests = len(results) - success_requests
    return BenchmarkSummary(
        label=label,
        coupon_id=coupon_id,
        shop_id=shop_id,
        initial_stock=initial_stock,
        final_stock=final_stock,
        initial_order_total=initial_order_total,
        final_order_total=final_order_total,
        total_requests=len(results),
        success_requests=success_requests,
        failed_requests=failed_requests,
        avg_ms=statistics.mean(elapsed_values) if elapsed_values else 0.0,
        p50_ms=percentile(elapsed_values, 0.50),
        p95_ms=percentile(elapsed_values, 0.95),
        p99_ms=percentile(elapsed_values, 0.99),
        max_ms=max(elapsed_values) if elapsed_values else 0.0,
        min_ms=min(elapsed_values) if elapsed_values else 0.0,
        throughput_rps=(len(results) / duration_s) if duration_s > 0 else 0.0,
        duration_s=duration_s,
    )


def print_summary(summary: BenchmarkSummary, errors: list[RequestResult]) -> None:
    sold_delta = summary.initial_stock - summary.final_stock
    order_delta = None
    if summary.initial_order_total >= 0 and summary.final_order_total >= 0:
        order_delta = summary.final_order_total - summary.initial_order_total
    print("\n=== 抢购压测结果 ===")
    print(f"标签: {summary.label}")
    print(f"优惠券 ID: {summary.coupon_id}")
    print(f"店铺 ID: {summary.shop_id}")
    print(f"初始库存: {summary.initial_stock}")
    print(f"最终库存: {summary.final_stock}")
    print(f"订单增量: {order_delta if order_delta is not None else '未统计'}")
    print(f"总请求数: {summary.total_requests}")
    print(f"成功请求: {summary.success_requests}")
    print(f"失败请求: {summary.failed_requests}")
    print(f"总耗时: {summary.duration_s:.2f}s")
    print(f"吞吐量: {summary.throughput_rps:.2f} req/s")
    print(f"平均耗时: {summary.avg_ms:.2f} ms")
    print(f"P50: {summary.p50_ms:.2f} ms")
    print(f"P95: {summary.p95_ms:.2f} ms")
    print(f"P99: {summary.p99_ms:.2f} ms")
    print(f"最小耗时: {summary.min_ms:.2f} ms")
    print(f"最大耗时: {summary.max_ms:.2f} ms")
    print("\n=== 一致性观察 ===")
    print(f"库存减少量: {sold_delta}")
    print(f"成功请求数 == 库存减少量: {'是' if summary.success_requests == sold_delta else '否'}")
    print(f"成功请求数 == 订单增量: {'未统计' if order_delta is None else ('是' if summary.success_requests == order_delta else '否')}")
    print(f"是否疑似超卖: {'是' if summary.success_requests > summary.initial_stock else '否'}")

    if errors:
        print("\n=== 失败样例（最多展示 8 条）===")
        for item in errors[:8]:
            print(
                f"user={item.user_account} status={item.status_code} "
                f"response_code={item.response_code} elapsed={item.elapsed_ms:.2f}ms error={item.error}"
            )


def maybe_write_json(output_json: str | None, summary: BenchmarkSummary, errors: list[RequestResult], args: argparse.Namespace) -> None:
    if not output_json:
        return
    output_path = Path(output_json)
    output_path.parent.mkdir(parents=True, exist_ok=True)
    payload = {
        "summary": asdict(summary),
        "params": {
            "base_url": args.base_url,
            "context_path": args.context_path,
            "coupon_id": args.coupon_id,
            "concurrency": args.concurrency,
            "requests": args.requests,
            "extra_requests": args.extra_requests,
            "max_users": args.max_users,
            "timeout": args.timeout,
            "label": args.label,
        },
        "errors": [
            {
                "user_account": item.user_account,
                "status_code": item.status_code,
                "response_code": item.response_code,
                "elapsed_ms": item.elapsed_ms,
                "error": item.error,
            }
            for item in errors[:20]
        ],
    }
    output_path.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"\n结果已写入: {output_path}")


def main() -> int:
    args = parse_args()

    print("=== 抢购压测配置 ===")
    print(f"目标优惠券: {args.coupon_id}")
    print(f"并发数: {args.concurrency}")
    print(f"超时时间: {args.timeout}s")
    print(f"标签: {args.label}")

    print("\n查询优惠券当前信息 ...")
    coupon = fetch_coupon_vo(args.base_url, args.context_path, args.coupon_id, args.timeout)
    initial_stock = int(coupon.get("stock") or 0)
    shop_id = int(coupon.get("shopId") or 0)
    title = coupon.get("title") or ""
    status = coupon.get("status")
    print(f"优惠券标题: {title}")
    print(f"当前库存: {initial_stock}")
    print(f"店铺 ID: {shop_id}")
    print(f"状态: {status}")
    if initial_stock <= 0:
        raise RuntimeError("当前优惠券库存为 0，无法进行抢购测试")
    if shop_id <= 0:
        raise RuntimeError("未获取到有效的 shopId，无法进行抢购测试")

    request_count = args.requests if args.requests is not None else initial_stock + args.extra_requests
    print(f"目标请求数: {request_count}")

    print("\n登录管理员，准备核对订单总数 ...")
    admin_cookie = None
    initial_order_total = -1
    try:
        admin_cookie = login_and_get_cookie(args.base_url, args.context_path, args.admin_account, args.admin_password, args.timeout)
        initial_order_total = fetch_coupon_order_total(args.base_url, args.context_path, admin_cookie, args.coupon_id, args.timeout)
        print(f"初始订单总数: {initial_order_total}")
    except Exception as exc:
        print(f"管理员登录或订单统计失败，本次跳过订单总数校验: {exc}")

    print("\n读取普通用户并批量登录 ...")
    accounts = read_user_accounts(args.users_csv, max(args.max_users, request_count))
    sessions = build_sessions(args.base_url, args.context_path, accounts, args.timeout)
    print(f"登录成功用户数: {len(sessions)}")
    if len(sessions) < request_count:
        raise RuntimeError(
            f"可用登录用户只有 {len(sessions)} 个，小于请求数 {request_count}。请提高 --max-users 或补更多测试用户。"
        )

    submit_url = build_url(args.base_url, args.context_path, "/couponOrder/submit")
    selected_sessions = sessions[:request_count]

    print("\n开始正式压测 ...")
    results, duration_s = run_benchmark(submit_url, args.coupon_id, shop_id, selected_sessions, args.concurrency, args.timeout)

    print("回查优惠券库存和订单总数 ...")
    final_coupon = fetch_coupon_vo(args.base_url, args.context_path, args.coupon_id, args.timeout)
    final_stock = int(final_coupon.get("stock") or 0)
    final_order_total = -1
    if admin_cookie:
        final_order_total = fetch_coupon_order_total(args.base_url, args.context_path, admin_cookie, args.coupon_id, args.timeout)

    summary = summarize(
        label=args.label,
        coupon_id=args.coupon_id,
        shop_id=shop_id,
        initial_stock=initial_stock,
        final_stock=final_stock,
        initial_order_total=initial_order_total,
        final_order_total=final_order_total,
        results=results,
        duration_s=duration_s,
    )
    errors = [item for item in results if not item.ok]
    print_summary(summary, errors)
    maybe_write_json(args.output_json, summary, errors, args)
    print("\n注意: 这个脚本会真实消耗优惠券库存并创建订单。")
    return 0 if summary.failed_requests == 0 else 1


if __name__ == "__main__":
    raise SystemExit(main())
