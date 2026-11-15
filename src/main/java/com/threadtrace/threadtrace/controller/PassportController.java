package com.threadtrace.threadtrace.controller;

import com.threadtrace.threadtrace.pattern.proxy.PassportAccessService;
import com.threadtrace.threadtrace.pattern.proxy.PassportAccessService.IssuePassportRequest;
import com.threadtrace.threadtrace.pattern.proxy.PassportAccessService.PassportViewResponse;
import com.threadtrace.threadtrace.service.QrCodeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class PassportController {

    private final PassportAccessService passportAccessService;
    private final QrCodeService qrCodeService;

    @PostMapping("/api/v1/passports")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OPERATOR', 'BRAND')")
    public PassportViewResponse issuePassport(@Valid @RequestBody IssuePassportRequest request) {
        return passportAccessService.issueOrUpdatePassport(request);
    }

    /**
     * Public & Role-Aware Digital Product Passport endpoint (FR7, FR8, C4).
     * Automatically redacts sensitive pricing & exact addresses for public consumers via Proxy.
     */
    @GetMapping("/passport/{passportCode}")
    public PassportViewResponse viewPassport(
            @PathVariable String passportCode,
            @RequestParam(required = false) Integer version) {
        return passportAccessService.getPassportView(passportCode, version);
    }

    @GetMapping("/passport/{passportCode}/versions")
    public List<Integer> getPassportVersionHistory(@PathVariable String passportCode) {
        return passportAccessService.listPassportVersions(passportCode);
    }

    @GetMapping(value = "/passport/{passportCode}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> getPassportQrCode(
            @PathVariable String passportCode,
            HttpServletRequest request) {
        // Ensure passport exists before generating QR
        passportAccessService.getPassportView(passportCode, null);

        String baseUrl = request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort();
        String passportUrl = baseUrl + "/passport/" + passportCode;
        byte[] pngBytes = qrCodeService.generateQrPng(passportUrl, 260, 260);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(pngBytes);
    }
}