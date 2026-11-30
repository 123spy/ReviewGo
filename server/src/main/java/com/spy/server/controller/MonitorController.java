package com.spy.server.controller;

import com.spy.server.annotation.AuthCheck;
import com.spy.server.common.BaseResponse;
import com.spy.server.constant.UserConstant;
import com.spy.server.observability.model.MonitorOverviewVO;
import com.spy.server.observability.model.TraceEventVO;
import com.spy.server.observability.model.TracePageVO;
import com.spy.server.observability.service.MonitorQueryService;
import com.spy.server.utils.ResultUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/monitor")
@RequiredArgsConstructor
public class MonitorController {

    private final MonitorQueryService monitorQueryService;

    @GetMapping("/overview")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<MonitorOverviewVO> overview(
            @RequestParam(defaultValue = "5") int minutes) {
        return ResultUtil.success(monitorQueryService.overview(minutes));
    }

    @GetMapping("/traces")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<TracePageVO> traces(
            @RequestParam(defaultValue = "15") int minutes,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String route,
            @RequestParam(required = false) Long minDurationMs) {
        return ResultUtil.success(monitorQueryService.listTraces(
                minutes, size, status, route, minDurationMs
        ));
    }

    @GetMapping("/trace")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<List<TraceEventVO>> traceDetail(@RequestParam String traceId) {
        return ResultUtil.success(monitorQueryService.traceDetail(traceId));
    }
}
