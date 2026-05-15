package com.allpick.controller;

import com.allpick.dto.TournamentBuildRequest;
import com.allpick.dto.TournamentBuildResponse;
import com.allpick.service.TournamentService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tournament")
public class TournamentController {

    private final TournamentService service;

    public TournamentController(TournamentService service) {
        this.service = service;
    }

    @PostMapping("/build")
    public TournamentBuildResponse build(@RequestBody TournamentBuildRequest req) {
        return service.build(req.category(), req.size());
    }
}
