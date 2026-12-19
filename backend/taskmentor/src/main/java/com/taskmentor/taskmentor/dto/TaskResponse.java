package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.Category;
import com.taskmentor.taskmentor.model.Task;

public record TaskResponse(
        Long taskId,
        String title,
        String description,
        Integer duration,
        Category category,
        Long mentorId,
        TaskCourseResponse course) {

    public static TaskResponse from(Task task) {
        return new TaskResponse(
                task.getTaskId(),
                task.getTitle(),
                task.getDescription(),
                task.getDuration(),
                task.getCategory(),
                task.getMentor().getMentorId(),
                task.getCourse() == null ? null : TaskCourseResponse.from(task.getCourse()));
    }
}
