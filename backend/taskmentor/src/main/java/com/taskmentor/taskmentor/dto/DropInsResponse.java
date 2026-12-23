package com.taskmentor.taskmentor.dto;

import java.util.List;

public record DropInsResponse(List<DropInResponse> dropIns, boolean more) {
}
