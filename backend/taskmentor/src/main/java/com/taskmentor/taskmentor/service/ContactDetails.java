package com.taskmentor.taskmentor.service;

public record ContactDetails(String meetingLink, String mentorEmail, String studentEmail) {

    public static final ContactDetails HIDDEN = new ContactDetails(null, null, null);
}
