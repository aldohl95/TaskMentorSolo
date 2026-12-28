package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.model.User;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

public class RegisterRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    @Size(max = 255, message = "Email must be at most 255 characters")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 12, message = "Password must be at least 12 characters")
    private String password;

    @NotBlank(message = "Role is required")
    @Pattern(regexp = "(?i)STUDENT|MENTOR", message = "Role must be STUDENT or MENTOR")
    private String role;

    @NotNull(message = "You must be 18 or older to join")
    @AssertTrue(message = "You must be 18 or older to join")
    private Boolean adult;

    @NotNull(message = "Read the tester privacy notice and agree to it first")
    @Positive(message = "Read the tester privacy notice and agree to it first")
    private Integer noticeVersion;

    public RegisterRequest() {}

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = User.normalizeEmail(email);
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Boolean getAdult() {
        return adult;
    }

    public void setAdult(Boolean adult) {
        this.adult = adult;
    }

    public Integer getNoticeVersion() {
        return noticeVersion;
    }

    public void setNoticeVersion(Integer noticeVersion) {
        this.noticeVersion = noticeVersion;
    }
}
