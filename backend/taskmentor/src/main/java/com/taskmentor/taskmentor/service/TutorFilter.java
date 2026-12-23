package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.exception.BadRequestException;
import com.taskmentor.taskmentor.util.CourseNumber;

record TutorFilter(String keyword, Long subjectId, String courseNumber) {

    static TutorFilter of(String keyword, Long subjectId, String courseNumber) {
        String words = keyword == null || keyword.isBlank() ? "" : keyword;
        String number = courseNumber == null || courseNumber.isBlank() ? null : CourseNumber.tidy(courseNumber);
        if (number != null && subjectId == null) {
            throw new BadRequestException("Choose a subject for that course number");
        }
        return new TutorFilter(words, subjectId, number);
    }
}
