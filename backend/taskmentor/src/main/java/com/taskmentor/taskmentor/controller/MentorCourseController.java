package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.CourseRequest;
import com.taskmentor.taskmentor.dto.CourseResponse;
import com.taskmentor.taskmentor.dto.DropCourseRequest;
import com.taskmentor.taskmentor.dto.DroppedCourseResponse;
import com.taskmentor.taskmentor.dto.OwnCourseResponse;
import com.taskmentor.taskmentor.security.AuthUser;
import com.taskmentor.taskmentor.service.CourseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/mentors/courses")
@PreAuthorize("hasRole('MENTOR')")
public class MentorCourseController {

    private final CourseService courseService;

    public MentorCourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping
    public List<OwnCourseResponse> list(@AuthenticationPrincipal AuthUser me) {
        return courseService.listOwn(me.userId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CourseResponse ask(@Valid @RequestBody CourseRequest request, @AuthenticationPrincipal AuthUser me) {
        return courseService.ask(me.userId(), request);
    }

    @DeleteMapping("/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelRequest(@PathVariable Long courseId, @AuthenticationPrincipal AuthUser me) {
        courseService.cancelRequest(me.userId(), courseId);
    }

    @PostMapping("/{courseId}/drop")
    public DroppedCourseResponse drop(@PathVariable Long courseId, @Valid @RequestBody DropCourseRequest request,
                                      @AuthenticationPrincipal AuthUser me) {
        return courseService.drop(me.userId(), courseId, request);
    }
}
