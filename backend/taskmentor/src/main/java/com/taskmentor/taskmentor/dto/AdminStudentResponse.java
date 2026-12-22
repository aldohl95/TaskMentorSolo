package com.taskmentor.taskmentor.dto;

import java.util.List;

public record AdminStudentResponse(Long studentId, String firstName, String lastName, String email, String collegeId,
                                   List<CollegeIdChangeResponse> changes) {
}
