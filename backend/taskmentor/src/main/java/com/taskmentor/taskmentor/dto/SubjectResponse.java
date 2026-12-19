package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.model.Subject;

public record SubjectResponse(Long subjectId, String name, boolean retired) {

    public static SubjectResponse from(Subject subject) {
        return new SubjectResponse(subject.getSubjectId(), subject.getName(), subject.isRetired());
    }
}
