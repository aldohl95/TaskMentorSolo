package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.AvailabilityRuleRequest;
import com.taskmentor.taskmentor.dto.AvailabilityRuleResponse;
import com.taskmentor.taskmentor.dto.SessionCancelRequest;
import com.taskmentor.taskmentor.dto.SlotResponse;
import com.taskmentor.taskmentor.security.AuthUser;
import com.taskmentor.taskmentor.service.AvailabilityService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/availability")
@PreAuthorize("hasRole('MENTOR')")
public class AvailabilityController {

    private final AvailabilityService availabilityService;

    public AvailabilityController(AvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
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

    @GetMapping("/slots")
    public List<SlotResponse> getMyUpcomingSlots(@AuthenticationPrincipal AuthUser me) {
        return availabilityService.getUpcomingSlots(me.userId());
    }
}
