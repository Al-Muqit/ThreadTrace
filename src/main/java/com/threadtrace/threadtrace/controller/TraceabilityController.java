package com.threadtrace.threadtrace.controller;

import com.threadtrace.threadtrace.dto.TraceabilityDtos.EnvironmentalSummaryDto;
import com.threadtrace.threadtrace.dto.TraceabilityDtos.TraceReportResponse;
import com.threadtrace.threadtrace.service.TraceabilityService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class TraceabilityController {

    private final TraceabilityService traceabilityService;

    @GetMapping("/trace/backward/{lotCode}")
    public TraceReportResponse getBackwardTrace(
            @PathVariable String lotCode,
            @RequestParam(defaultValue = "STANDARD") String strategy) {
        return traceabilityService.traceBackward(lotCode, strategy);
    }

    @GetMapping("/trace/forward/{lotCode}")
    public TraceReportResponse getForwardTrace(
            @PathVariable String lotCode,
            @RequestParam(defaultValue = "STANDARD") String strategy) {
        return traceabilityService.traceForward(lotCode, strategy);
    }

    @GetMapping("/impact/{lotCode}")
    public EnvironmentalSummaryDto getEnvironmentalFootprint(
            @PathVariable String lotCode,
            @RequestParam(defaultValue = "ECO_CERTIFIED") String strategy) {
        return traceabilityService.traceBackward(lotCode, strategy).environmentalFootprint();
    }
}