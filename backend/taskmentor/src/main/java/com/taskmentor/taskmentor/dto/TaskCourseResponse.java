package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.model.MentorCourse;
import com.taskmentor.taskmentor.model.Slot;

import java.util.List;

public record TaskCourseResponse(Long courseId, Long subjectId, String subject, String number) {

    public static List<TaskCourseResponse> listedOn(Slot slot) {
        return slot.getCourses().stream().map(TaskCourseResponse::from).toList();
    }

    static TaskCourseResponse from(MentorCourse course) {
        return new TaskCourseResponse(course.getCourseId(), course.getSubject().getSubjectId(),
                course.getSubject().getName(), course.getNumber());
    }
}
