package com.taskmentor.taskmentor.dto;

public record TutorCardResponse(MentorProfileResponse mentor, NextOpenResponse nextOpen, DropInResponse nextDropIn) {
}
