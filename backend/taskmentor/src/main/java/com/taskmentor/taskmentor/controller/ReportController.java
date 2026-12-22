package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.HoursReportResponse;
import com.taskmentor.taskmentor.security.AuthUser;
import com.taskmentor.taskmentor.service.HoursReport;
import com.taskmentor.taskmentor.util.HoursCsv;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasRole('MENTOR')")
public class ReportController {

    private final HoursReport hoursReport;

    public ReportController(HoursReport hoursReport) {
        this.hoursReport = hoursReport;
    }

    @GetMapping("/hours")
    public HoursReportResponse hours(@RequestParam(required = false) LocalDate from,
                                     @RequestParam(required = false) LocalDate to,
                                     @AuthenticationPrincipal AuthUser me) {
        return hoursReport.forMentor(me.userId(), from, to);
    }

    @GetMapping("/hours.csv")
    public ResponseEntity<String> hoursCsv(@RequestParam(required = false) LocalDate from,
                                           @RequestParam(required = false) LocalDate to,
                                           @AuthenticationPrincipal AuthUser me) {
        return HoursCsv.forTutor(hoursReport.forMentor(me.userId(), from, to));
    }
}
