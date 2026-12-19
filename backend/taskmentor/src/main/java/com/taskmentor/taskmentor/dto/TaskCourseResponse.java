package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.model.MentorCourse;

public record TaskCourseResponse(Long subjectId, String subject, String number) {

    static TaskCourseResponse from(MentorCourse course) {
        return new TaskCourseResponse(course.getSubject().getSubjectId(), course.getSubject().getName(),
                course.getNumber());
    }
}
