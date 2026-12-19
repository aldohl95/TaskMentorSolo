package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.AdminCourseResponse;
import com.taskmentor.taskmentor.dto.CourseReasonRequest;
import com.taskmentor.taskmentor.dto.CourseResponse;
import com.taskmentor.taskmentor.dto.WithdrawnCourseResponse;
import com.taskmentor.taskmentor.security.AuthUser;
import com.taskmentor.taskmentor.service.CourseService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/courses")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCourseController {

    private final CourseService courseService;

    public AdminCourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping
    public List<AdminCourseResponse> listRequests() {
        return courseService.listRequests();
    }

    @PostMapping("/{courseId}/approve")
    public CourseResponse approve(@PathVariable Long courseId, @AuthenticationPrincipal AuthUser me) {
        return courseService.approve(courseId, me.userId());
    }

    @PostMapping("/{courseId}/refuse")
    public CourseResponse refuse(@PathVariable Long courseId, @Valid @RequestBody CourseReasonRequest request,
                                 @AuthenticationPrincipal AuthUser me) {
        return courseService.refuse(courseId, request.reason(), me.userId());
    }

    @PostMapping("/{courseId}/withdraw")
    public WithdrawnCourseResponse withdraw(@PathVariable Long courseId, @Valid @RequestBody CourseReasonRequest request,
                                            @AuthenticationPrincipal AuthUser me) {
        return courseService.withdraw(courseId, request.reason(), me.userId());
    }
}
