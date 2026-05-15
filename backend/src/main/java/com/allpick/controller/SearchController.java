package com.allpick.controller;

import com.allpick.dto.SearchRequest;
import com.allpick.dto.SearchResponse;
import com.allpick.service.SearchService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class SearchController {

    private final SearchService service;

    public SearchController(SearchService service) {
        this.service = service;
    }

    @PostMapping("/search")
    public SearchResponse search(@RequestBody SearchRequest req) {
        return service.search(req);
    }
}
