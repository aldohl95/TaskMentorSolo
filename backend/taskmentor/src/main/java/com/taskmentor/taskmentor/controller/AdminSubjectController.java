package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.RetiredRequest;
import com.taskmentor.taskmentor.dto.SubjectRequest;
import com.taskmentor.taskmentor.dto.SubjectResponse;
import com.taskmentor.taskmentor.service.SubjectService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/subjects")
@PreAuthorize("hasRole('ADMIN')")
public class AdminSubjectController {

    private final SubjectService subjectService;

    public AdminSubjectController(SubjectService subjectService) {
        this.subjectService = subjectService;
    }

    @GetMapping
    public List<SubjectResponse> list() {
        return subjectService.listAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SubjectResponse create(@Valid @RequestBody SubjectRequest request) {
        return subjectService.create(request);
    }

    @PutMapping("/{subjectId}/name")
    public SubjectResponse rename(@PathVariable Long subjectId, @Valid @RequestBody SubjectRequest request) {
        return subjectService.rename(subjectId, request.name());
    }

    @PutMapping("/{subjectId}/retired")
    public SubjectResponse setRetired(@PathVariable Long subjectId, @Valid @RequestBody RetiredRequest request) {
        return subjectService.setRetired(subjectId, request.retired());
    }
}
