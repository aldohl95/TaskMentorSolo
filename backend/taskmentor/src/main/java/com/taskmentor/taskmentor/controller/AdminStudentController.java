package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.AdminStudentResponse;
import com.taskmentor.taskmentor.dto.CollegeIdChangeRequest;
import com.taskmentor.taskmentor.dto.StudentSearchRequest;
import com.taskmentor.taskmentor.security.AuthUser;
import com.taskmentor.taskmentor.service.AdminStudentService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/admin/students")
@PreAuthorize("hasRole('ADMIN')")
public class AdminStudentController {

    private final AdminStudentService adminStudentService;

    public AdminStudentController(AdminStudentService adminStudentService) {
        this.adminStudentService = adminStudentService;
    }

    @PostMapping("/search")
    public AdminStudentResponse search(@Valid @RequestBody StudentSearchRequest request) {
        return adminStudentService.findByEmail(request.email());
    }

    @PutMapping("/{studentId}/college-id")
    public AdminStudentResponse changeCollegeId(@PathVariable Long studentId,
                                                @Valid @RequestBody CollegeIdChangeRequest request,
                                                @AuthenticationPrincipal AuthUser me) {
        return adminStudentService.changeCollegeId(me.userId(), studentId, request, Instant.now());
    }
}
