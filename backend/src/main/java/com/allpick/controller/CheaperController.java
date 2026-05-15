package com.allpick.controller;

import com.allpick.dto.CheaperRequest;
import com.allpick.dto.CheaperResponse;
import com.allpick.service.CheaperService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cheaper")
public class CheaperController {

    private final CheaperService service;

    public CheaperController(CheaperService service) {
        this.service = service;
    }

    @PostMapping
    public CheaperResponse find(@RequestBody CheaperRequest req) {
        return service.find(req.url(), req.productName());
    }
}
