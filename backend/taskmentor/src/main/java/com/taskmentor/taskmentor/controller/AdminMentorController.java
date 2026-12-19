package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.AdminMentorResponse;
import com.taskmentor.taskmentor.dto.RefuseMentorRequest;
import com.taskmentor.taskmentor.dto.RemoveMentorRequest;
import com.taskmentor.taskmentor.dto.RemovedMentorResponse;
import com.taskmentor.taskmentor.dto.StandingRequest;
import com.taskmentor.taskmentor.enums.ApprovalStatus;
import com.taskmentor.taskmentor.security.AuthUser;
import com.taskmentor.taskmentor.service.MentorApproval;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/mentors")
@PreAuthorize("hasRole('ADMIN')")
public class AdminMentorController {

    private final MentorApproval mentorApproval;

    public AdminMentorController(MentorApproval mentorApproval) {
        this.mentorApproval = mentorApproval;
    }

    @GetMapping
    public List<AdminMentorResponse> list(@RequestParam ApprovalStatus status) {
        return mentorApproval.list(status);
    }

    @PostMapping("/{mentorId}/approve")
    public AdminMentorResponse approve(@PathVariable Long mentorId, @Valid @RequestBody StandingRequest request,
                                       @AuthenticationPrincipal AuthUser me) {
        return mentorApproval.approve(mentorId, request.standing(), me.userId());
    }

    @PostMapping("/{mentorId}/refuse")
    public AdminMentorResponse refuse(@PathVariable Long mentorId, @Valid @RequestBody RefuseMentorRequest request,
                                      @AuthenticationPrincipal AuthUser me) {
        return mentorApproval.refuse(mentorId, request.reason(), me.userId());
    }

    @PostMapping("/{mentorId}/remove")
    public RemovedMentorResponse remove(@PathVariable Long mentorId, @Valid @RequestBody RemoveMentorRequest request,
                                        @AuthenticationPrincipal AuthUser me) {
        return mentorApproval.remove(mentorId, request.reason(), me.userId());
    }

    @PostMapping("/{mentorId}/restore")
    public AdminMentorResponse restore(@PathVariable Long mentorId, @AuthenticationPrincipal AuthUser me) {
        return mentorApproval.restore(mentorId, me.userId());
    }

    @PutMapping("/{mentorId}/standing")
    public AdminMentorResponse changeStanding(@PathVariable Long mentorId, @Valid @RequestBody StandingRequest request,
                                              @AuthenticationPrincipal AuthUser me) {
        return mentorApproval.changeStanding(mentorId, request.standing(), me.userId());
    }
}
