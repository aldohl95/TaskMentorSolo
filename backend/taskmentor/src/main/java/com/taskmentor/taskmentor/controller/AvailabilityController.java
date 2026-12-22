package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.AvailabilityRuleRequest;
import com.taskmentor.taskmentor.dto.AvailabilityRuleResponse;
import com.taskmentor.taskmentor.dto.HourLogResponse;
import com.taskmentor.taskmentor.dto.LogHoursRequest;
import com.taskmentor.taskmentor.dto.LoggableSessionResponse;
import com.taskmentor.taskmentor.dto.SessionCancelRequest;
import com.taskmentor.taskmentor.dto.SessionTopicsRequest;
import com.taskmentor.taskmentor.dto.SessionTopicsResponse;
import com.taskmentor.taskmentor.dto.SlotResponse;
import com.taskmentor.taskmentor.dto.UncoveredBookingsResponse;
import com.taskmentor.taskmentor.enums.SessionScope;
import com.taskmentor.taskmentor.security.AuthUser;
import com.taskmentor.taskmentor.service.AvailabilityService;
import com.taskmentor.taskmentor.service.HourLogService;
import com.taskmentor.taskmentor.service.SessionTopics;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/availability")
@PreAuthorize("hasRole('MENTOR')")
public class AvailabilityController {

    private final AvailabilityService availabilityService;
    private final SessionTopics sessionTopics;
    private final HourLogService hourLogService;

    public AvailabilityController(AvailabilityService availabilityService, SessionTopics sessionTopics,
                                  HourLogService hourLogService) {
        this.availabilityService = availabilityService;
        this.sessionTopics = sessionTopics;
        this.hourLogService = hourLogService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AvailabilityRuleResponse publish(@Valid @RequestBody AvailabilityRuleRequest request,
                                            @AuthenticationPrincipal AuthUser me) {
        return availabilityService.publish(me.userId(), request);
    }

    @PostMapping("/slots/{slotId}/cancel")
    public SlotResponse cancelSession(@PathVariable Long slotId, @Valid @RequestBody SessionCancelRequest request,
                                      @AuthenticationPrincipal AuthUser me) {
        return availabilityService.cancelSession(me.userId(), slotId, request);
    }

    @PostMapping("/slots/{slotId}/hours")
    @ResponseStatus(HttpStatus.CREATED)
    public HourLogResponse logHours(@PathVariable Long slotId, @Valid @RequestBody LogHoursRequest request,
                                    @AuthenticationPrincipal AuthUser me) {
        return hourLogService.log(me.userId(), slotId, request, Instant.now());
    }

    @GetMapping("/hours")
    public List<LoggableSessionResponse> findLoggable(@AuthenticationPrincipal AuthUser me) {
        return hourLogService.findLoggable(me.userId(), Instant.now());
    }

    @PutMapping("/slots/{slotId}/hours")
    public HourLogResponse changeHours(@PathVariable Long slotId, @Valid @RequestBody LogHoursRequest request,
                                       @AuthenticationPrincipal AuthUser me) {
        return hourLogService.change(me.userId(), slotId, request, Instant.now());
    }

    @GetMapping("/slots/{slotId}/topics/uncovered")
    public UncoveredBookingsResponse findUncovered(@PathVariable Long slotId, @RequestParam SessionScope scope,
                                                   @RequestParam(required = false) List<Long> courseIds,
                                                   @AuthenticationPrincipal AuthUser me) {
        return sessionTopics.findUncovered(me.userId(), slotId, scope, courseIds);
    }

    @PutMapping("/slots/{slotId}/topics")
    public SessionTopicsResponse changeTopics(@PathVariable Long slotId,
                                              @Valid @RequestBody SessionTopicsRequest request,
                                              @AuthenticationPrincipal AuthUser me) {
        return sessionTopics.change(me.userId(), slotId, request);
    }

    @GetMapping("/slots")
    public List<SlotResponse> getMyUpcomingSlots(@AuthenticationPrincipal AuthUser me) {
        return availabilityService.getUpcomingSlots(me.userId());
    }
}
