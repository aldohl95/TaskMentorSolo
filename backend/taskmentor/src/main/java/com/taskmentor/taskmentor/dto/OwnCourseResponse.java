package com.taskmentor.taskmentor.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record OwnCourseResponse(@JsonUnwrapped CourseResponse course, long upcomingBookings) {
}
