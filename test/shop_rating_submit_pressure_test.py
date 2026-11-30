#!/usr/bin/env python3
from __future__ import annotations

import argparse
import csv
import http.cookiejar
import json
import random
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
DEFAULT_LOGIN_PATH = "/user/login"
DEFAULT_LIST_SHOPS_PATH = "/shop/list/page/vo"
DEFAULT_SUBMIT_PATH = "/shopRating/submit"


@dataclass
class AccountSession:
    user_account: str
    user_password: str
    cookie_header: str


@dataclass
class RatingTask:
    user_account: str
    cookie_header: str
    shop_id: int
    score: int


@dataclass
class RequestResult:
    ok: bool
    elapsed_ms: float
    status_code: int
    response_code: int | None
    error: str | None
    user_account: str
    shop_id: int


@dataclass
class BenchmarkSummary:
    label: str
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
    parser = argparse.ArgumentParser(description="压测店铺评分提交接口，适合对比引入 RabbitMQ 前后的平均耗时。")
    parser.add_argument("--base-url", default=DEFAULT_BASE_URL)
    parser.add_argument("--context-path", default=DEFAULT_CONTEXT_PATH)
    parser.add_argument("--users-csv", default=DEFAULT_USERS_CSV)
    parser.add_argument("--login-path", default=DEFAULT_LOGIN_PATH)
    parser.add_argument("--list-shops-path", default=DEFAULT_LIST_SHOPS_PATH)
    parser.add_argument("--submit-path", default=DEFAULT_SUBMIT_PATH)
    parser.add_argument("--concurrency", type=int, default=50)
    parser.add_argument("--requests", type=int, default=200)
    parser.add_argument("--warmup", type=int, default=10)
    parser.add_argument("--timeout", type=float, default=5.0)
    parser.add_argument("--max-users", type=int, default=300)
    parser.add_argument("--shop-page-size", type=int, default=100)
    parser.add_argument("--label", default="shop-rating-submit-baseline")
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


def login_account(login_url: str, user_account: str, user_password: str, timeout: float) -> AccountSession | None:
    cookie_jar = http.cookiejar.CookieJar()
    opener = request.build_opener(request.HTTPCookieProcessor(cookie_jar))
    payload = json.dumps({
        "userAccount": user_account,
        "userPassword": user_password
    }).encode("utf-8")
    req = request.Request(
        login_url,
        data=payload,
        headers={"Content-Type": "application/json; charset=utf-8"},
        method="POST",
    )
    try:
        with opener.open(req, timeout=timeout) as response:
            result = json.loads(response.read().decode("utf-8"))
    except Exception:
        return None

    if result.get("code") != 0:
        return None

    cookie_header = "; ".join(f"{cookie.name}={cookie.value}" for cookie in cookie_jar)
    if not cookie_header:
        return None

    return AccountSession(
        user_account=user_account,
        user_password=user_password,
        cookie_header=cookie_header,
    )


def build_sessions(accounts: list[tuple[str, str]], login_url: str, timeout: float) -> list[AccountSession]:
    sessions: list[AccountSession] = []
    lock = threading.Lock()

    def worker(item: tuple[str, str]) -> None:
        session = login_account(login_url, item[0], item[1], timeout)
        if session:
            with lock:
                sessions.append(session)

    with ThreadPoolExecutor(max_workers=min(32, max(4, len(accounts)))) as executor:
        futures = [executor.submit(worker, item) for item in accounts]
        for future in as_completed(futures):
            future.result()

    return sessions


def fetch_shop_ids(list_url: str, page_size: int, timeout: float) -> list[int]:
    payload = json.dumps({
        "current": 1,
        "pageSize": page_size
    }).encode("utf-8")
    req = request.Request(
        list_url,
        data=payload,
        headers={"Content-Type": "application/json; charset=utf-8"},
        method="POST",
    )
    with request.urlopen(req, timeout=timeout) as response:
        result = json.loads(response.read().decode("utf-8"))

    if result.get("code") != 0:
        raise RuntimeError(f"拉取店铺列表失败: {result.get('message')}")

    records = (((result.get("data") or {}).get("records")) or [])
    shop_ids = [int(item["id"]) for item in records if item.get("id")]
    if not shop_ids:
        raise RuntimeError("没有从当前数据库里取到可评分的店铺 ID")
    return shop_ids


def build_rating_tasks(sessions: list[AccountSession], shop_ids: list[int], request_count: int) -> list[RatingTask]:
    combos: list[RatingTask] = []
    shuffled_shops = list(shop_ids)
    random.shuffle(shuffled_shops)
    for session in sessions:
        for shop_id in shuffled_shops:
            combos.append(
                RatingTask(
                    user_account=session.user_account,
                    cookie_header=session.cookie_header,
                    shop_id=shop_id,
                    score=random.randint(1, 5),
                )
            )

    if len(combos) < request_count:
        raise RuntimeError(
            f"可用的唯一评分组合只有 {len(combos)} 个，小于请求数 {request_count}。"
            f"请增加用户数、增加店铺数，或降低 --requests。"
        )

    random.shuffle(combos)
    return combos[:request_count]


def submit_rating(submit_url: str, task: RatingTask, timeout: float) -> RequestResult:
    started = time.perf_counter()
    payload = json.dumps({
        "shopId": task.shop_id,
        "score": task.score
    }).encode("utf-8")
    req = request.Request(
        submit_url,
        data=payload,
        headers={
            "Content-Type": "application/json; charset=utf-8",
            "Cookie": task.cookie_header,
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
            user_account=task.user_account,
            shop_id=task.shop_id,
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
            user_account=task.user_account,
            shop_id=task.shop_id,
        )
    except Exception as exc:
        elapsed_ms = (time.perf_counter() - started) * 1000
        return RequestResult(
            ok=False,
            elapsed_ms=elapsed_ms,
            status_code=0,
            response_code=None,
            error=str(exc),
            user_account=task.user_account,
            shop_id=task.shop_id,
        )


def run_warmup(submit_url: str, tasks: list[RatingTask], warmup: int, timeout: float) -> None:
    for task in tasks[:warmup]:
        submit_rating(submit_url, task, timeout)


def run_benchmark(submit_url: str, tasks: list[RatingTask], concurrency: int, timeout: float) -> tuple[list[RequestResult], float]:
    results: list[RequestResult] = []
    lock = threading.Lock()
    started = time.perf_counter()

    with ThreadPoolExecutor(max_workers=concurrency) as executor:
        futures = [executor.submit(submit_rating, submit_url, task, timeout) for task in tasks]
        for future in as_completed(futures):
            result = future.result()
            with lock:
                results.append(result)

    duration_s = time.perf_counter() - started
    return results, duration_s


def summarize(label: str, results: list[RequestResult], duration_s: float) -> BenchmarkSummary:
    elapsed_values = [item.elapsed_ms for item in results]
    success_requests = sum(1 for item in results if item.ok)
    failed_requests = len(results) - success_requests
    return BenchmarkSummary(
        label=label,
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
    print("\n=== 压测结果 ===")
    print(f"标签: {summary.label}")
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
    if errors:
        print("\n=== 失败样例（最多展示 5 条）===")
        for item in errors[:5]:
            print(
                f"user={item.user_account} shopId={item.shop_id} status={item.status_code} "
                f"response_code={item.response_code} elapsed={item.elapsed_ms:.2f}ms error={item.error}"
            )


def maybe_write_json(output_json: str | None, summary: BenchmarkSummary, args: argparse.Namespace) -> None:
    if not output_json:
        return
    output_path = Path(output_json)
    output_path.parent.mkdir(parents=True, exist_ok=True)
    output_path.write_text(
        json.dumps(
            {
                "summary": asdict(summary),
                "params": {
                    "base_url": args.base_url,
                    "context_path": args.context_path,
                    "users_csv": args.users_csv,
                    "concurrency": args.concurrency,
                    "requests": args.requests,
                    "warmup": args.warmup,
                    "timeout": args.timeout,
                    "max_users": args.max_users,
                    "shop_page_size": args.shop_page_size,
                    "label": args.label,
                },
            },
            ensure_ascii=False,
            indent=2,
        ),
        encoding="utf-8",
    )
    print(f"\n结果已写入: {output_path}")


def main() -> int:
    args = parse_args()
    login_url = build_url(args.base_url, args.context_path, args.login_path)
    list_url = build_url(args.base_url, args.context_path, args.list_shops_path)
    submit_url = build_url(args.base_url, args.context_path, args.submit_path)

    print("=== 压测配置 ===")
    print(f"登录接口: {login_url}")
    print(f"店铺列表接口: {list_url}")
    print(f"评分提交接口: {submit_url}")
    print(f"并发数: {args.concurrency}")
    print(f"总请求数: {args.requests}")
    print(f"预热请求: {args.warmup}")
    print(f"超时时间: {args.timeout}s")
    print(f"标签: {args.label}")

    print("\n读取压测账号 ...")
    accounts = read_user_accounts(args.users_csv, args.max_users)
    print(f"候选普通用户: {len(accounts)}")

    print("批量登录账号，获取 session ...")
    sessions = build_sessions(accounts, login_url, args.timeout)
    print(f"登录成功账号数: {len(sessions)}")
    if not sessions:
        raise RuntimeError("没有可用的登录账号，无法压测评分提交接口")

    print("拉取当前数据库里的店铺 ID ...")
    shop_ids = fetch_shop_ids(list_url, args.shop_page_size, args.timeout)
    print(f"可用店铺数: {len(shop_ids)}")

    tasks = build_rating_tasks(sessions, shop_ids, args.requests + args.warmup)
    warmup_tasks = tasks[:args.warmup]
    benchmark_tasks = tasks[args.warmup:]

    print("\n开始预热 ...")
    run_warmup(submit_url, warmup_tasks, args.warmup, args.timeout)

    print("开始正式压测 ...")
    results, duration_s = run_benchmark(submit_url, benchmark_tasks, args.concurrency, args.timeout)
    summary = summarize(args.label, results, duration_s)
    errors = [item for item in results if not item.ok]
    print_summary(summary, errors)
    maybe_write_json(args.output_json, summary, args)
    print("\n注意: 该脚本会真实写入评分数据。要做 RabbitMQ 前后严格对比，建议先重置或重建测试数据后再跑第二次。")
    return 0 if summary.failed_requests == 0 else 1


if __name__ == "__main__":
    raise SystemExit(main())
