package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.ai.AiService;
import com.dundermufflin.backend.dto.AiDtos.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
public class AiController {
    private final AiService ai;
    public AiController(AiService ai) { this.ai = ai; }

    @GetMapping("/status")
    public AiStatus status() { return ai.status(); }

    @PostMapping("/ask")
    public AiResponse ask(@Valid @RequestBody AskRequest request) { return ai.ask(request); }

    @PostMapping("/insights")
    public AiResponse insights() { return ai.insights(); }
}
