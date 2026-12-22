package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.AdminAttendanceResponse;
import com.taskmentor.taskmentor.dto.AdminSessionResponse;
import com.taskmentor.taskmentor.dto.SettleReasonRequest;
import com.taskmentor.taskmentor.dto.ToSettleResponse;
import com.taskmentor.taskmentor.enums.AttendanceStatus;
import com.taskmentor.taskmentor.enums.HourLogStatus;
import com.taskmentor.taskmentor.security.AuthUser;
import com.taskmentor.taskmentor.service.HourSettlement;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminHoursController {

    private final HourSettlement settlement;

    public AdminHoursController(HourSettlement settlement) {
        this.settlement = settlement;
    }

    @GetMapping("/attendance")
    public ToSettleResponse findToSettle() {
        return settlement.findToSettle(Instant.now());
    }

    @PostMapping("/attendance/{attendanceId}/confirm")
    public AdminAttendanceResponse confirmRow(@PathVariable Long attendanceId, @AuthenticationPrincipal AuthUser me) {
        return settlement.settleRow(me.userId(), attendanceId, AttendanceStatus.ADMIN_CONFIRMED, null, Instant.now());
    }

    @PostMapping("/attendance/{attendanceId}/reject")
    public AdminAttendanceResponse rejectRow(@PathVariable Long attendanceId,
                                             @Valid @RequestBody SettleReasonRequest request,
                                             @AuthenticationPrincipal AuthUser me) {
        return settlement.settleRow(me.userId(), attendanceId, AttendanceStatus.REJECTED, request.reason(), Instant.now());
    }

    @PostMapping("/hours/{hourLogId}/confirm")
    public AdminSessionResponse confirmSession(@PathVariable Long hourLogId, @AuthenticationPrincipal AuthUser me) {
        return settlement.settleSession(me.userId(), hourLogId, HourLogStatus.ADMIN_CONFIRMED, null, Instant.now());
    }

    @PostMapping("/hours/{hourLogId}/reject")
    public AdminSessionResponse rejectSession(@PathVariable Long hourLogId,
                                              @Valid @RequestBody SettleReasonRequest request,
                                              @AuthenticationPrincipal AuthUser me) {
        return settlement.settleSession(me.userId(), hourLogId, HourLogStatus.REJECTED, request.reason(), Instant.now());
    }
}
