package com.taskmentor.taskmentor.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record OwnStudentProfileResponse(@JsonUnwrapped StudentProfileResponse profile, String collegeId) {
}
