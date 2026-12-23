package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.MentorProfileRequest;
import com.taskmentor.taskmentor.dto.MentorProfileResponse;
import com.taskmentor.taskmentor.dto.OwnMentorProfileResponse;
import com.taskmentor.taskmentor.dto.SaveResult;
import com.taskmentor.taskmentor.dto.TutorDirectoryResponse;
import com.taskmentor.taskmentor.security.AuthUser;
import com.taskmentor.taskmentor.service.MentorProfileService;
import com.taskmentor.taskmentor.service.TutorDirectory;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/mentors")
public class MentorProfileController {

    private final MentorProfileService mentorProfileService;
    private final TutorDirectory tutorDirectory;

    public MentorProfileController(MentorProfileService mentorProfileService, TutorDirectory tutorDirectory) {
        this.mentorProfileService = mentorProfileService;
        this.tutorDirectory = tutorDirectory;
    }

    /** Idempotent save of the caller's own profile: 201 the first time, 200 afterwards. */
    @PutMapping("/profile")
    @PreAuthorize("hasAnyRole('MENTOR', 'STUDENT')")
    public ResponseEntity<OwnMentorProfileResponse> saveMyProfile(@Valid @RequestBody MentorProfileRequest request,
                                                                  @AuthenticationPrincipal AuthUser me) {
        SaveResult<OwnMentorProfileResponse> result = mentorProfileService.createOrUpdateProfile(me.userId(), request);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.body());
    }

    @GetMapping("/profile")
    @PreAuthorize("hasAnyRole('MENTOR', 'STUDENT')")
    public OwnMentorProfileResponse getMyProfile(@AuthenticationPrincipal AuthUser me) {
        return mentorProfileService.getProfileByUserId(me.userId());
    }

    @GetMapping("/{mentorId}/profile")
    public MentorProfileResponse getMentorProfile(@PathVariable Long mentorId) {
        return mentorProfileService.getProfileByMentorId(mentorId);
    }

    @GetMapping("/directory")
    @PreAuthorize("hasRole('STUDENT')")
    public TutorDirectoryResponse findTutors(@RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) Long subjectId,
                                             @RequestParam(required = false) String courseNumber,
                                             @RequestParam(defaultValue = "20") int size,
                                             @AuthenticationPrincipal AuthUser me) {
        return tutorDirectory.find(me.userId(), keyword, subjectId, courseNumber, size);
    }

    @GetMapping("/search")
    public List<MentorProfileResponse> searchMentors(@RequestParam(required = false) String keyword,
                                                     @RequestParam(required = false) String industry,
                                                     @RequestParam(required = false) String expertise,
                                                     @RequestParam(required = false) Long subjectId,
                                                     @RequestParam(required = false) String courseNumber) {
        boolean searching = subjectId != null || (keyword != null && !keyword.isEmpty());
        if (!searching && industry != null && !industry.isEmpty()) {
            return mentorProfileService.filterByIndustry(industry);
        } else if (!searching && expertise != null && !expertise.isEmpty()) {
            return mentorProfileService.filterByExpertise(expertise);
        }
        return mentorProfileService.searchMentors(keyword, subjectId, courseNumber);
    }
}
