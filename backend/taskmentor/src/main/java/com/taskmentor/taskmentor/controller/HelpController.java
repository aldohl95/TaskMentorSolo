package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.HelpResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelpController {

    private final HelpResponse help;

    public HelpController(@Value("${support.email}") String supportEmail) {
        this.help = new HelpResponse(supportEmail.trim());
    }

    @GetMapping("/api/help")
    public HelpResponse help() {
        return help;
    }
}
