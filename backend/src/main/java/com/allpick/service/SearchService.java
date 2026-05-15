package com.allpick.service;

import com.allpick.dto.SearchRequest;
import com.allpick.dto.SearchResponse;
import com.allpick.dto.SearchResponse.NaverResult;
import com.allpick.dto.SearchResponse.Product;
import com.allpick.dto.SearchResponse.Results;
import com.allpick.dto.SearchResponse.VideoExtraction;
import com.allpick.service.llm.ClaudeClient;
import com.allpick.service.naver.NaverShoppingClient;
import com.allpick.service.youtube.YouTubeClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SearchService {

    private static final Logger log = LoggerFactory.getLogger(SearchService.class);

    private final SearchLinkBuilder links;
    private final NaverShoppingClient naver;
    private final YouTubeClient youtube;
    private final ClaudeClient claude;

    public SearchService(SearchLinkBuilder links, NaverShoppingClient naver,
                         YouTubeClient youtube, ClaudeClient claude) {
        this.links = links;
        this.naver = naver;
        this.youtube = youtube;
        this.claude = claude;
    }

    public SearchResponse search(SearchRequest req) {
        String query;
        VideoExtraction extracted = null;

        if (req.youtubeUrl() != null && !req.youtubeUrl().isBlank()) {
            extracted = extractFromVideo(req.youtubeUrl());
            query = extracted.products().isEmpty()
                    ? extracted.videoTitle()
                    : extracted.products().get(0).ko();
        } else {
            query = req.query() == null ? "" : req.query().trim();
        }

        NaverResult naverResult = lookupNaver(query);

        Results results = new Results(
                naverResult,
                links.coupang(query),
                links.aliexpress(query),
                links.danggn(query),
                links.bunjang(query)
        );

        return new SearchResponse(query, extracted, results);
    }

    private VideoExtraction extractFromVideo(String url) {
        if (!youtube.isConfigured()) {
            return new VideoExtraction("[YouTube API 키 미설정]", null, null, List.of());
        }
        YouTubeClient.Video v;
        try {
            v = youtube.fetch(url);
        } catch (Exception e) {
            log.warn("YouTube fetch failed: {}", e.getMessage());
            return new VideoExtraction("[영상 조회 실패: " + e.getMessage() + "]", null, null, List.of());
        }

        List<Product> products = List.of();
        if (claude.isConfigured()) {
            try {
                products = claude.extractProducts(v.title(), v.description());
            } catch (Exception e) {
                log.warn("Claude extraction failed (will fall back to video title): {}", e.getMessage());
            }
        }
        String thumbnail = "https://i.ytimg.com/vi/" + v.id() + "/hqdefault.jpg";
        return new VideoExtraction(v.title(), thumbnail, v.channel(), products);
    }

    private NaverResult lookupNaver(String query) {
        if (query.isBlank() || !naver.isConfigured()) {
            return new NaverResult(null, List.of());
        }
        try {
            return naver.search(query);
        } catch (Exception e) {
            log.warn("Naver search failed: {}", e.getMessage());
            return new NaverResult(null, List.of());
        }
    }
}
