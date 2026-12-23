package com.taskmentor.taskmentor.dto;

public record VerifyEmailResponse(Result result) {

    public enum Result { VERIFIED, ALREADY_VERIFIED }
}
