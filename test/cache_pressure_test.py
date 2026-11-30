#!/usr/bin/env python3
"""
压测店铺详情接口，方便对比“未加缓存”和“加缓存后”的效果。

推荐使用方式：
1. 先在当前版本运行一次，记录 avg / p95 / req/s
2. 后续你自己引入 Redis 缓存后，再用同一组参数运行一次
3. 对比两次结果，就能很直观看到缓存收益
"""

from __future__ import annotations

import argparse
import ast
import http.cookiejar
import json
import math
import random
import statistics
import sys
import threading
import time
from concurrent.futures import ThreadPoolExecutor, as_completed
from dataclasses import dataclass, asdict
from pathlib import Path
from typing import Any
from urllib import error as urllib_error, parse, request


DEFAULT_BASE_URL = "http://127.0.0.1:8080"
DEFAULT_CONTEXT_PATH = "/api"
DEFAULT_ENDPOINT = "/shop/get/vo"
DEFAULT_METHOD = "GET"


@dataclass
class RequestResult:
    ok: bool
    status_code: int
    elapsed_ms: float
    response_code: int | None
    error: str | None
    scenario_name: str


@dataclass
class BenchmarkSummary:
    label: str
    total_requests: int
    success_requests: int
    failed_requests: int
    http_errors: int
    business_errors: int
    avg_ms: float
    p50_ms: float
    p95_ms: float
    p99_ms: float
    max_ms: float
    min_ms: float
    throughput_rps: float
    duration_s: float


@dataclass
class ScenarioSummary:
    name: str
    total_requests: int
    success_requests: int
    failed_requests: int
    avg_ms: float
    p95_ms: float


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="压测去哪评店铺详情接口，观察高并发下的接口耗时表现。"
    )
    parser.add_argument("--base-url", default=DEFAULT_BASE_URL, help="后端服务地址，默认 http://127.0.0.1:8080")
    parser.add_argument("--context-path", default=DEFAULT_CONTEXT_PATH, help="接口上下文路径，默认 /api")
    parser.add_argument("--endpoint", default=DEFAULT_ENDPOINT, help="要压测的接口路径，默认 /shop/get/vo")
    parser.add_argument("--method", default=DEFAULT_METHOD, choices=["GET", "POST"], help="请求方法，默认 GET")
    parser.add_argument("--shop-id", type=int, help="店铺 id。默认 GET /shop/get/vo 时建议传")
    parser.add_argument("--concurrency", type=int, default=80, help="并发数，默认 80")
    parser.add_argument("--requests", dest="request_count", type=int, default=800, help="总请求数，默认 800")
    parser.add_argument("--duration", type=int, help="持续压测时长（秒）。设置后会忽略 --requests")
    parser.add_argument("--warmup", type=int, default=20, help="正式压测前的预热请求数，默认 20")
    parser.add_argument("--timeout", type=float, default=5.0, help="单请求超时时间（秒），默认 5")
    parser.add_argument("--label", default="baseline", help="本次压测标签，例如 before-redis / after-redis")
    parser.add_argument("--login-account", help="需要带登录态压测时填写用户账号")
    parser.add_argument("--login-password", help="需要带登录态压测时填写用户密码")
    parser.add_argument("--json-body", help="POST 接口的 JSON body，支持 {shop_id} 占位符")
    parser.add_argument("--body-file", help="从文件读取 JSON body，支持 {shop_id} 占位符")
    parser.add_argument("--samples-file", help="从 JSON 文件读取一组压测样例并随机混合请求")
    parser.add_argument("--output-json", help="可选，将压测结果保存为 json 文件")
    args = parser.parse_args()
    if args.method == "GET" and not args.shop_id and not args.json_body and not args.body_file and not args.samples_file:
        parser.error("GET 模式下至少需要提供 --shop-id，或者提供可用于构造请求的 JSON body。")
    return args


def build_url(base_url: str, context_path: str, endpoint: str) -> str:
    return f"{base_url.rstrip('/')}{context_path}{endpoint}"


def login_and_get_cookie_header(base_url: str, context_path: str, account: str, password: str, timeout: float) -> str:
    login_url = build_url(base_url, context_path, "/user/login")
    cookie_jar = http.cookiejar.CookieJar()
    opener = request.build_opener(request.HTTPCookieProcessor(cookie_jar))
    payload = json.dumps({"userAccount": account, "userPassword": password}).encode("utf-8")
    req = request.Request(
        login_url,
        data=payload,
        headers={"Content-Type": "application/json; charset=utf-8"},
        method="POST",
    )
    with opener.open(req, timeout=timeout) as response:
        response_payload = json.loads(response.read().decode("utf-8"))

    if response_payload.get("code") != 0:
        raise RuntimeError(
            f"登录失败: code={response_payload.get('code')} message={response_payload.get('message')}"
        )

    return "; ".join(f"{cookie.name}={cookie.value}" for cookie in cookie_jar)


def percentile(values: list[float], p: float) -> float:
    if not values:
        return 0.0
    if len(values) == 1:
        return values[0]
    values = sorted(values)
    rank = (len(values) - 1) * p
    lower = math.floor(rank)
    upper = math.ceil(rank)
    if lower == upper:
        return values[lower]
    return values[lower] + (values[upper] - values[lower]) * (rank - lower)


@dataclass
class RequestScenario:
    name: str
    method: str
    query_string: str
    body_bytes: bytes | None
    weight: int


def build_request_payload(args: argparse.Namespace) -> tuple[str, bytes | None]:
    body_text = None
    if args.body_file:
        body_text = Path(args.body_file).read_text(encoding="utf-8")
    elif args.json_body:
        body_text = args.json_body

    if body_text is not None:
        body_text = body_text.replace("{shop_id}", str(args.shop_id) if args.shop_id is not None else "")

    if args.method == "GET":
        if body_text:
            body_data = parse_body_text(body_text)
            query_string = parse.urlencode(body_data)
        else:
            query_data = {"id": args.shop_id}
            query_string = parse.urlencode(query_data)
        return query_string, None

    if body_text:
        normalized = json.dumps(parse_body_text(body_text), ensure_ascii=False).encode("utf-8")
    else:
        normalized = json.dumps({"id": args.shop_id}, ensure_ascii=False).encode("utf-8")
    return "", normalized


def parse_body_text(body_text: str) -> dict[str, Any]:
    try:
        parsed = json.loads(body_text)
    except json.JSONDecodeError:
        # 兼容 PowerShell 下常见的单引号字典风格输入
        parsed = ast.literal_eval(body_text)
    if not isinstance(parsed, dict):
        raise ValueError("请求体必须是 JSON 对象")
    return parsed


def build_scenarios(args: argparse.Namespace) -> list[RequestScenario]:
    if args.samples_file:
        return build_scenarios_from_file(args)

    query_string, body_bytes = build_request_payload(args)
    return [
        RequestScenario(
            name="default",
            method=args.method,
            query_string=query_string,
            body_bytes=body_bytes,
            weight=1,
        )
    ]


def build_scenarios_from_file(args: argparse.Namespace) -> list[RequestScenario]:
    samples_path = Path(args.samples_file)
    payload = json.loads(samples_path.read_text(encoding="utf-8"))
    if not isinstance(payload, list) or not payload:
        raise ValueError("samples-file 必须是非空 JSON 数组")

    scenarios: list[RequestScenario] = []
    for index, item in enumerate(payload, start=1):
        if not isinstance(item, dict):
            raise ValueError("samples-file 中的每一项都必须是对象")

        sample_name = str(item.get("name") or f"sample_{index}")
        sample_method = str(item.get("method") or args.method).upper()
        sample_weight = int(item.get("weight") or 1)
        sample_shop_id = item.get("shop_id", args.shop_id)

        body_source = None
        if "body" in item:
            body_source = item["body"]
        elif "query" in item:
            body_source = item["query"]
        elif "params" in item:
            body_source = item["params"]

        sample_args = argparse.Namespace(
            method=sample_method,
            shop_id=sample_shop_id,
            json_body=json.dumps(body_source, ensure_ascii=False) if body_source is not None else None,
            body_file=None,
        )
        query_string, body_bytes = build_request_payload(sample_args)
        scenarios.append(
            RequestScenario(
                name=sample_name,
                method=sample_method,
                query_string=query_string,
                body_bytes=body_bytes,
                weight=max(sample_weight, 1),
            )
        )
    return scenarios


def choose_scenario(scenarios: list[RequestScenario]) -> RequestScenario:
    if len(scenarios) == 1:
        return scenarios[0]
    return random.choices(scenarios, weights=[item.weight for item in scenarios], k=1)[0]


def request_once(
    url: str,
    scenario: RequestScenario,
    timeout: float,
    cookie_header: str | None,
) -> RequestResult:
    started = time.perf_counter()
    target_url = url if not scenario.query_string else f"{url}?{scenario.query_string}"
    headers: dict[str, str] = {}
    if cookie_header:
        headers["Cookie"] = cookie_header
    if scenario.method == "POST":
        headers["Content-Type"] = "application/json; charset=utf-8"
    req = request.Request(target_url, data=scenario.body_bytes, headers=headers, method=scenario.method)

    try:
        with request.urlopen(req, timeout=timeout) as response:
            elapsed_ms = (time.perf_counter() - started) * 1000
            raw_text = response.read().decode("utf-8", errors="replace")
            try:
                payload: dict[str, Any] = json.loads(raw_text)
            except Exception:
                payload = {}

        business_code = payload.get("code")
        ok = response.status == 200 and business_code == 0
        error_message = None
        if not ok:
            error_message = payload.get("message") or raw_text[:200]

        return RequestResult(
            ok=ok,
            status_code=response.status,
            elapsed_ms=elapsed_ms,
            response_code=business_code,
            error=error_message,
            scenario_name=scenario.name,
        )
    except urllib_error.HTTPError as exc:
        elapsed_ms = (time.perf_counter() - started) * 1000
        raw_text = exc.read().decode("utf-8", errors="replace")
        try:
            payload = json.loads(raw_text)
        except Exception:
            payload = {}
        return RequestResult(
            ok=False,
            status_code=exc.code,
            elapsed_ms=elapsed_ms,
            response_code=payload.get("code"),
            error=payload.get("message") or raw_text[:200] or str(exc),
            scenario_name=scenario.name,
        )
    except Exception as exc:
        elapsed_ms = (time.perf_counter() - started) * 1000
        return RequestResult(
            ok=False,
            status_code=0,
            elapsed_ms=elapsed_ms,
            response_code=None,
            error=str(exc),
            scenario_name=scenario.name,
        )


def run_warmup(
    url: str,
    scenarios: list[RequestScenario],
    timeout: float,
    warmup_count: int,
    cookie_header: str | None,
) -> None:
    if warmup_count <= 0:
        return
    for _ in range(warmup_count):
        scenario = choose_scenario(scenarios)
        request_once(url, scenario, timeout, cookie_header)


def run_benchmark(
    url: str,
    scenarios: list[RequestScenario],
    concurrency: int,
    request_count: int,
    timeout: float,
    cookie_header: str | None,
) -> tuple[list[RequestResult], float]:
    lock = threading.Lock()
    results: list[RequestResult] = []
    started = time.perf_counter()

    with ThreadPoolExecutor(max_workers=concurrency) as executor:
        futures = [
            executor.submit(request_once, url, choose_scenario(scenarios), timeout, cookie_header)
            for _ in range(request_count)
        ]
        for future in as_completed(futures):
            result = future.result()
            with lock:
                results.append(result)

    duration_s = time.perf_counter() - started
    return results, duration_s


def run_benchmark_for_duration(
    url: str,
    scenarios: list[RequestScenario],
    concurrency: int,
    duration_seconds: int,
    timeout: float,
    cookie_header: str | None,
) -> tuple[list[RequestResult], float]:
    results: list[RequestResult] = []
    lock = threading.Lock()
    stop_at = time.perf_counter() + duration_seconds

    def worker() -> list[RequestResult]:
        worker_results: list[RequestResult] = []
        while time.perf_counter() < stop_at:
            scenario = choose_scenario(scenarios)
            worker_results.append(
                request_once(url, scenario, timeout, cookie_header)
            )
        return worker_results

    started = time.perf_counter()
    with ThreadPoolExecutor(max_workers=concurrency) as executor:
        futures = [executor.submit(worker) for _ in range(concurrency)]
        for future in as_completed(futures):
            worker_results = future.result()
            with lock:
                results.extend(worker_results)

    duration_s = time.perf_counter() - started
    return results, duration_s


def summarize(label: str, results: list[RequestResult], duration_s: float) -> BenchmarkSummary:
    elapsed_values = [item.elapsed_ms for item in results]
    success_requests = sum(1 for item in results if item.ok)
    failed_requests = len(results) - success_requests
    http_errors = sum(1 for item in results if item.status_code not in (0, 200))
    business_errors = sum(
        1
        for item in results
        if item.status_code == 200 and item.response_code not in (None, 0)
    )

    return BenchmarkSummary(
        label=label,
        total_requests=len(results),
        success_requests=success_requests,
        failed_requests=failed_requests,
        http_errors=http_errors,
        business_errors=business_errors,
        avg_ms=statistics.mean(elapsed_values) if elapsed_values else 0.0,
        p50_ms=percentile(elapsed_values, 0.50),
        p95_ms=percentile(elapsed_values, 0.95),
        p99_ms=percentile(elapsed_values, 0.99),
        max_ms=max(elapsed_values) if elapsed_values else 0.0,
        min_ms=min(elapsed_values) if elapsed_values else 0.0,
        throughput_rps=(len(results) / duration_s) if duration_s > 0 else 0.0,
        duration_s=duration_s,
    )


def summarize_by_scenario(results: list[RequestResult]) -> list[ScenarioSummary]:
    grouped: dict[str, list[RequestResult]] = {}
    for item in results:
        grouped.setdefault(item.scenario_name, []).append(item)

    summaries: list[ScenarioSummary] = []
    for name, items in grouped.items():
        elapsed_values = [item.elapsed_ms for item in items]
        summaries.append(
            ScenarioSummary(
                name=name,
                total_requests=len(items),
                success_requests=sum(1 for item in items if item.ok),
                failed_requests=sum(1 for item in items if not item.ok),
                avg_ms=statistics.mean(elapsed_values) if elapsed_values else 0.0,
                p95_ms=percentile(elapsed_values, 0.95),
            )
        )
    summaries.sort(key=lambda item: item.total_requests, reverse=True)
    return summaries

    return BenchmarkSummary(
        label=label,
        total_requests=len(results),
        success_requests=success_requests,
        failed_requests=failed_requests,
        http_errors=http_errors,
        business_errors=business_errors,
        avg_ms=statistics.mean(elapsed_values) if elapsed_values else 0.0,
        p50_ms=percentile(elapsed_values, 0.50),
        p95_ms=percentile(elapsed_values, 0.95),
        p99_ms=percentile(elapsed_values, 0.99),
        max_ms=max(elapsed_values) if elapsed_values else 0.0,
        min_ms=min(elapsed_values) if elapsed_values else 0.0,
        throughput_rps=(len(results) / duration_s) if duration_s > 0 else 0.0,
        duration_s=duration_s,
    )


def print_summary(summary: BenchmarkSummary, errors: list[RequestResult], scenario_summaries: list[ScenarioSummary]) -> None:
    print("\n=== 压测结果 ===")
    print(f"标签: {summary.label}")
    print(f"总请求数: {summary.total_requests}")
    print(f"成功请求: {summary.success_requests}")
    print(f"失败请求: {summary.failed_requests}")
    print(f"HTTP 错误: {summary.http_errors}")
    print(f"业务错误: {summary.business_errors}")
    print(f"总耗时: {summary.duration_s:.2f}s")
    print(f"吞吐量: {summary.throughput_rps:.2f} req/s")
    print(f"平均耗时: {summary.avg_ms:.2f} ms")
    print(f"P50: {summary.p50_ms:.2f} ms")
    print(f"P95: {summary.p95_ms:.2f} ms")
    print(f"P99: {summary.p99_ms:.2f} ms")
    print(f"最小耗时: {summary.min_ms:.2f} ms")
    print(f"最大耗时: {summary.max_ms:.2f} ms")

    if scenario_summaries:
        print("\n=== 场景分布（最多展示 8 条）===")
        for item in scenario_summaries[:8]:
            print(
                f"{item.name}: total={item.total_requests} success={item.success_requests} "
                f"failed={item.failed_requests} avg={item.avg_ms:.2f}ms p95={item.p95_ms:.2f}ms"
            )

    if errors:
        print("\n=== 失败样例（最多展示 5 条）===")
        for item in errors[:5]:
            print(
                f"scenario={item.scenario_name} status={item.status_code} response_code={item.response_code} "
                f"elapsed={item.elapsed_ms:.2f}ms error={item.error}"
            )


def maybe_write_json(
    output_json: str | None,
    summary: BenchmarkSummary,
    scenario_summaries: list[ScenarioSummary],
    args: argparse.Namespace,
) -> None:
    if not output_json:
        return
    output_path = Path(output_json)
    output_path.parent.mkdir(parents=True, exist_ok=True)
    payload = {
        "summary": asdict(summary),
        "scenarios": [asdict(item) for item in scenario_summaries],
        "params": {
            "base_url": args.base_url,
            "context_path": args.context_path,
            "endpoint": args.endpoint,
            "method": args.method,
            "shop_id": args.shop_id,
            "concurrency": args.concurrency,
            "request_count": args.request_count,
            "duration": args.duration,
            "warmup": args.warmup,
            "timeout": args.timeout,
            "label": args.label,
            "with_login": bool(args.login_account and args.login_password),
            "samples_file": args.samples_file,
        },
    }
    output_path.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"\n结果已写入: {output_path}")


def main() -> int:
    args = parse_args()
    url = build_url(args.base_url, args.context_path, args.endpoint)
    cookie_header: str | None = None
    scenarios = build_scenarios(args)

    print("=== 压测配置 ===")
    print(f"目标接口: {url}")
    if args.samples_file:
        print(f"请求场景文件: {args.samples_file}")
        print(f"场景数量: {len(scenarios)}")
    else:
        print(f"请求方法: {args.method}")
    if args.shop_id is not None:
        print(f"店铺 ID: {args.shop_id}")
    print(f"并发数: {args.concurrency}")
    if args.duration:
        print(f"持续时长: {args.duration}s")
    else:
        print(f"总请求数: {args.request_count}")
    print(f"预热请求: {args.warmup}")
    print(f"超时时间: {args.timeout}s")
    print(f"标签: {args.label}")

    if args.login_account and args.login_password:
        print("正在登录，获取 session ...")
        cookie_header = login_and_get_cookie_header(
            args.base_url,
            args.context_path,
            args.login_account,
            args.login_password,
            args.timeout,
        )
        print("登录成功，将带 session 压测。")
    else:
        print("未提供账号密码，本次将以匿名请求压测。")

    print("\n开始预热 ...")
    run_warmup(url, scenarios, args.timeout, args.warmup, cookie_header)

    print("开始正式压测 ...")
    if args.duration:
        results, duration_s = run_benchmark_for_duration(
            url=url,
            scenarios=scenarios,
            concurrency=args.concurrency,
            duration_seconds=args.duration,
            timeout=args.timeout,
            cookie_header=cookie_header,
        )
    else:
        results, duration_s = run_benchmark(
            url=url,
            scenarios=scenarios,
            concurrency=args.concurrency,
            request_count=args.request_count,
            timeout=args.timeout,
            cookie_header=cookie_header,
        )

    summary = summarize(args.label, results, duration_s)
    scenario_summaries = summarize_by_scenario(results)
    errors = [item for item in results if not item.ok]
    print_summary(summary, errors, scenario_summaries)
    maybe_write_json(args.output_json, summary, scenario_summaries, args)

    return 0 if summary.failed_requests == 0 else 1


if __name__ == "__main__":
    raise SystemExit(main())
