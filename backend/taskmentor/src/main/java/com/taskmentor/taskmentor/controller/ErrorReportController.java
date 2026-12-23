package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.ErrorReportRequest;
import com.taskmentor.taskmentor.service.ErrorReports;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/error-reports")
public class ErrorReportController {

    private final ErrorReports errorReports;

    public ErrorReportController(ErrorReports errorReports) {
        this.errorReports = errorReports;
    }

    @PostMapping
    public ResponseEntity<Void> report(@Valid @RequestBody ErrorReportRequest request) {
        errorReports.record(request, Instant.now());
        return ResponseEntity.accepted().build();
    }
}
