package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.Standing;
import com.taskmentor.taskmentor.model.MentorProfile;

import java.util.List;

public record MentorProfileResponse(
        Long mentorId,
        Long userId,
        String firstName,
        String lastName,
        String bio,
        Standing standing,
        String major,
        Integer gradYear,
        String department,
        String roleTitle,
        String company,
        String yrsExp,
        String industries,
        String expertise,
        String photoUrl,
        List<TaskResponse> tasks) {

    public static MentorProfileResponse withOfferedTasks(MentorProfile mentor) {
        return from(mentor, mentor.getTasks().stream().filter(task -> !task.isHidden()).map(TaskResponse::from).toList());
    }

    public static MentorProfileResponse from(MentorProfile mentor, List<TaskResponse> tasks) {
        return new MentorProfileResponse(
                mentor.getMentorId(),
                mentor.getUser().getUserId(),
                mentor.getFirstName(),
                mentor.getLastName(),
                mentor.getBio(),
                mentor.getStanding(),
                mentor.getMajor(),
                mentor.getGradYear(),
                mentor.getDepartment(),
                mentor.getRoleTitle(),
                mentor.getCompany(),
                mentor.getYrsExp(),
                mentor.getIndustries(),
                mentor.getExpertise(),
                mentor.getPhotoUrl(),
                tasks);
    }
}
