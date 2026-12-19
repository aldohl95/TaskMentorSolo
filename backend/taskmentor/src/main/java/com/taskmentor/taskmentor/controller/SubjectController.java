package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.SubjectResponse;
import com.taskmentor.taskmentor.dto.TutoredSubjectResponse;
import com.taskmentor.taskmentor.service.SubjectService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/subjects")
public class SubjectController {

    private final SubjectService subjectService;

    public SubjectController(SubjectService subjectService) {
        this.subjectService = subjectService;
    }

    @GetMapping
    @PreAuthorize("hasRole('MENTOR')")
    public List<SubjectResponse> listOpen() {
        return subjectService.listOpen();
    }

    @GetMapping("/tutored")
    public List<TutoredSubjectResponse> listTutored() {
        return subjectService.listTutored();
    }
}
