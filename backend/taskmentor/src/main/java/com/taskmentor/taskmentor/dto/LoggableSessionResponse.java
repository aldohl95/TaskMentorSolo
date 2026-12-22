package com.taskmentor.taskmentor.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record LoggableSessionResponse(Long slotId, OffsetDateTime startsAt, OffsetDateTime endsAt, boolean dropIn,
                                      long lengthMinutes, OffsetDateTime logClosesAt, boolean open,
                                      List<BookedStudentResponse> students, List<AttendeeResponse> checkIns,
                                      HourLogResponse log) {
}
