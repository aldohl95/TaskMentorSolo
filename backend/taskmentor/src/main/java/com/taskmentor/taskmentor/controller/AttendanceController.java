package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.MyAttendanceResponse;
import com.taskmentor.taskmentor.enums.AttendanceStatus;
import com.taskmentor.taskmentor.security.AuthUser;
import com.taskmentor.taskmentor.service.AttendanceService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/attendance")
@PreAuthorize("hasRole('STUDENT')")
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @GetMapping("/mine")
    public List<MyAttendanceResponse> findMine(@AuthenticationPrincipal AuthUser me) {
        return attendanceService.findMine(me.userId(), Instant.now());
    }

    @PostMapping("/{attendanceId}/confirm")
    public MyAttendanceResponse confirm(@PathVariable Long attendanceId, @AuthenticationPrincipal AuthUser me) {
        return attendanceService.answer(me.userId(), attendanceId, AttendanceStatus.CONFIRMED, Instant.now());
    }

    @PostMapping("/{attendanceId}/dispute")
    public MyAttendanceResponse dispute(@PathVariable Long attendanceId, @AuthenticationPrincipal AuthUser me) {
        return attendanceService.answer(me.userId(), attendanceId, AttendanceStatus.DISPUTED, Instant.now());
    }
}
