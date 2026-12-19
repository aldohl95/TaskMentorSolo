package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.CourseStatus;
import com.taskmentor.taskmentor.model.MentorCourse;

public record CourseResponse(
        Long courseId,
        Long subjectId,
        String subject,
        String number,
        CourseStatus status,
        String reason) {

    public static CourseResponse from(MentorCourse course) {
        return new CourseResponse(
                course.getCourseId(),
                course.getSubject().getSubjectId(),
                course.getSubject().getName(),
                course.getNumber(),
                course.getStatus(),
                course.getReason());
    }
}
