package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.ErrorReportKind;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ErrorReportRequest(
        @NotNull ErrorReportKind kind,
        @NotNull @Pattern(regexp = "[A-Za-z0-9_]{1,60}") String errorType,
        @NotNull @Size(max = 200)
        @Pattern(regexp = "((GET|POST|PUT|DELETE) )?/[A-Za-z_:/-]*(\\.csv)?") String place,
        Integer status,
        @Size(max = 10)
        List<@NotNull @Size(max = 100)
        @Pattern(regexp = "([A-Za-z0-9_]+|\\[])(/([A-Za-z0-9_]+|\\[]))*+") String> fields,
        @Size(max = 10) List<@NotNull @Pattern(regexp = "[A-Za-z0-9_-]{1,100}\\.js:\\d{1,9}:\\d{1,9}") String> positions,
        @NotNull @Pattern(regexp = "[0-9a-f]{7,40}|unknown") String version,
        @NotNull @Pattern(regexp = "(Chrome|Edge|Firefox|Safari|Other)( \\d{1,4})?") String browser,
        @NotNull @Pattern(regexp = "STUDENT|MENTOR|ADMIN|SIGNED_OUT") String role) {

    public ErrorReportRequest {
        fields = fields == null ? List.of() : fields;
        positions = positions == null ? List.of() : positions;
    }

    @AssertTrue(message = "Only a server error has a status, from 500 to 599")
    boolean isStatusRight() {
        return kind == ErrorReportKind.SERVER_ERROR ? status != null && status >= 500 && status <= 599 : status == null;
    }
}
