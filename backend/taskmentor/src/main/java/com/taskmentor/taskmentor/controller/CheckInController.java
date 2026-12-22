package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.CheckInRequest;
import com.taskmentor.taskmentor.dto.CheckInResponse;
import com.taskmentor.taskmentor.security.AuthUser;
import com.taskmentor.taskmentor.service.CheckInService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/check-ins")
@PreAuthorize("hasRole('STUDENT')")
public class CheckInController {

    private final CheckInService checkInService;

    public CheckInController(CheckInService checkInService) {
        this.checkInService = checkInService;
    }

    @PostMapping
    public CheckInResponse checkIn(@RequestBody CheckInRequest request, @AuthenticationPrincipal AuthUser me) {
        return checkInService.checkIn(me.userId(), request.code());
    }
}
