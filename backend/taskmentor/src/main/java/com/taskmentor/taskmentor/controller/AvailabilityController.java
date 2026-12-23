package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.AvailabilityRuleRequest;
import com.taskmentor.taskmentor.dto.AvailabilityRuleResponse;
import com.taskmentor.taskmentor.dto.EndHoursRequest;
import com.taskmentor.taskmentor.dto.HourLogResponse;
import com.taskmentor.taskmentor.dto.LogHoursRequest;
import com.taskmentor.taskmentor.dto.LoggableSessionResponse;
import com.taskmentor.taskmentor.dto.MovePreview;
import com.taskmentor.taskmentor.dto.MoveRequest;
import com.taskmentor.taskmentor.dto.MoveResponse;
import com.taskmentor.taskmentor.dto.SessionCancelRequest;
import com.taskmentor.taskmentor.dto.SessionChangePreview;
import com.taskmentor.taskmentor.dto.SessionChangeResponse;
import com.taskmentor.taskmentor.dto.SessionTopicsRequest;
import com.taskmentor.taskmentor.dto.SessionTopicsResponse;
import com.taskmentor.taskmentor.dto.ShortenRequest;
import com.taskmentor.taskmentor.dto.SlotResponse;
import com.taskmentor.taskmentor.dto.UncoveredBookingsResponse;
import com.taskmentor.taskmentor.enums.SessionScope;
import com.taskmentor.taskmentor.security.AuthUser;
import com.taskmentor.taskmentor.service.AvailabilityService;
import com.taskmentor.taskmentor.service.HourLogService;
import com.taskmentor.taskmentor.service.MoveTarget;
import com.taskmentor.taskmentor.service.SessionMoving;
import com.taskmentor.taskmentor.service.SessionShortening;
import com.taskmentor.taskmentor.service.SessionTopics;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@RestController
@RequestMapping("/api/availability")
@PreAuthorize("hasRole('MENTOR')")
public class AvailabilityController {

    private final AvailabilityService availabilityService;
    private final SessionTopics sessionTopics;
    private final HourLogService hourLogService;
    private final SessionShortening sessionShortening;
    private final SessionMoving sessionMoving;

    public AvailabilityController(AvailabilityService availabilityService, SessionTopics sessionTopics,
                                  HourLogService hourLogService, SessionShortening sessionShortening,
                                  SessionMoving sessionMoving) {
        this.availabilityService = availabilityService;
        this.sessionTopics = sessionTopics;
        this.hourLogService = hourLogService;
        this.sessionShortening = sessionShortening;
        this.sessionMoving = sessionMoving;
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

    @GetMapping("/slots/{slotId}/shorten")
    public SessionChangePreview previewShorten(@PathVariable Long slotId, @RequestParam SessionScope scope,
                                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime startTime,
                                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime endTime,
                                               @AuthenticationPrincipal AuthUser me) {
        return sessionShortening.previewShorten(me.userId(), slotId, scope, startTime, endTime);
    }

    @PostMapping("/slots/{slotId}/shorten")
    public SessionChangeResponse shorten(@PathVariable Long slotId, @Valid @RequestBody ShortenRequest request,
                                         @AuthenticationPrincipal AuthUser me) {
        return sessionShortening.shorten(me.userId(), slotId, request);
    }

    @GetMapping("/slots/{slotId}/end-hours")
    public SessionChangePreview previewEndHours(@PathVariable Long slotId, @AuthenticationPrincipal AuthUser me) {
        return sessionShortening.previewEndHours(me.userId(), slotId);
    }

    @PostMapping("/slots/{slotId}/end-hours")
    public SessionChangeResponse endHours(@PathVariable Long slotId, @Valid @RequestBody EndHoursRequest request,
                                          @AuthenticationPrincipal AuthUser me) {
        return sessionShortening.endHours(me.userId(), slotId, request);
    }

    @GetMapping("/slots/{slotId}/move")
    public MovePreview previewMove(@PathVariable Long slotId, @RequestParam SessionScope scope,
                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                   @RequestParam(required = false) DayOfWeek dayOfWeek,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime startTime,
                                   @AuthenticationPrincipal AuthUser me) {
        return sessionMoving.preview(me.userId(), slotId, new MoveTarget(scope, date, dayOfWeek, startTime));
    }

    @PostMapping("/slots/{slotId}/move")
    public MoveResponse move(@PathVariable Long slotId, @Valid @RequestBody MoveRequest request,
                             @AuthenticationPrincipal AuthUser me) {
        return sessionMoving.move(me.userId(), slotId, request);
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
