package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.AuthResponse;

public record NewLogin(String token, AuthResponse details) {

    @Override
    public String toString() {
        return "NewLogin[details=" + details + "]";
    }
}
