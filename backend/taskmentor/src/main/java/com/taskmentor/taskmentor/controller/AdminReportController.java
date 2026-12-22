package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.HoursReportResponse;
import com.taskmentor.taskmentor.service.HoursReport;
import com.taskmentor.taskmentor.util.HoursCsv;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/admin/reports")
@PreAuthorize("hasRole('ADMIN')")
public class AdminReportController {

    private final HoursReport hoursReport;

    public AdminReportController(HoursReport hoursReport) {
        this.hoursReport = hoursReport;
    }

    @GetMapping("/hours")
    public HoursReportResponse hours(@RequestParam(required = false) LocalDate from,
                                     @RequestParam(required = false) LocalDate to,
                                     @RequestParam(required = false) Long mentorId) {
        return hoursReport.forAdmin(mentorId, from, to);
    }

    @GetMapping("/hours.csv")
    public ResponseEntity<String> hoursCsv(@RequestParam(required = false) LocalDate from,
                                           @RequestParam(required = false) LocalDate to,
                                           @RequestParam(required = false) Long mentorId) {
        return HoursCsv.forAdmin(hoursReport.forAdmin(mentorId, from, to));
    }
}
