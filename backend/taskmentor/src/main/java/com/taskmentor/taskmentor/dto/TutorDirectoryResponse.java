package com.taskmentor.taskmentor.dto;

import java.util.List;

public record TutorDirectoryResponse(List<TutorCardResponse> tutors, boolean more) {
}
