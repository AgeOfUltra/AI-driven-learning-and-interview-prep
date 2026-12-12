package com.ai.assistant.learning.assistant.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SpaController {

    @GetMapping({"/", "/login", "/signup", "/dashboard", "/admin", "/error", "/topics/{slug}"})
    String forwardToFrontend() {
        return "forward:/index.html";
    }
}