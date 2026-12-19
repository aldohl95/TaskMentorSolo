package com.taskmentor.taskmentor.dto;

import java.util.List;

public record TutoredSubjectResponse(Long subjectId, String name, List<String> courseNumbers) {
}
