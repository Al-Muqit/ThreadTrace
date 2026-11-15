package com.threadtrace.threadtrace.controller;

import com.threadtrace.threadtrace.service.BulkIngestionService;
import com.threadtrace.threadtrace.service.BulkIngestionService.BulkIngestionReport;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/ingest")
@RequiredArgsConstructor
public class BulkIngestionController {

    private final BulkIngestionService bulkIngestionService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('OPERATOR')")
    public BulkIngestionReport uploadSupplyChainFile(@RequestParam("file") MultipartFile file) {
        return bulkIngestionService.ingestFile(file);
    }
}