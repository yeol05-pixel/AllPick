package com.allpick.service;

import com.allpick.dto.CheaperResponse;
import com.allpick.dto.CheaperResponse.Source;
import com.allpick.dto.SearchResponse.LinkOnly;
import com.allpick.dto.SearchResponse.NaverResult;
import com.allpick.service.llm.ClaudeClient;
import com.allpick.service.naver.NaverShoppingClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class CheaperService {

    private static final Logger log = LoggerFactory.getLogger(CheaperService.class);

    private final UrlExtractorService extractor;
    private final ClaudeClient claude;
    private final NaverShoppingClient naver;

    public CheaperService(UrlExtractorService extractor, ClaudeClient claude, NaverShoppingClient naver) {
        this.extractor = extractor;
        this.claude = claude;
        this.naver = naver;
    }

    /**
     * URL 또는 productName으로 알리 직구 후보 + 네이버 가격을 함께 반환.
     * - url만 있을 때: og:title 추출 → Claude로 정제 → 검색
     * - productName 직접 입력 시: 그대로 검색 (URL은 참고용)
     */
    public CheaperResponse find(String url, String manualProductName) {
        String rawTitle = null;
        String image = null;
        String extractError = null;
        CheaperResponse.Product product;

        if (manualProductName != null && !manualProductName.isBlank()) {
            // 수동 입력 경로 — Claude로 영문도 만들어줌
            var cleaned = claude.isConfigured() ? claude.cleanProductName(manualProductName) : null;
            product = cleaned != null
                    ? new CheaperResponse.Product(cleaned.ko(), cleaned.en())
                    : new CheaperResponse.Product(manualProductName.trim(), manualProductName.trim());
        } else {
            if (url == null || url.isBlank()) {
                throw new IllegalArgumentException("URL 또는 상품명을 입력해주세요");
            }
            UrlExtractorService.Extraction ex = extractor.extract(url);
            rawTitle = ex.title();
            image = ex.image();
            extractError = ex.error();

            if (!ex.ok()) {
                // 추출 실패 → product 없이 source 정보만 반환 (프론트가 수동 입력 폼 노출)
                return new CheaperResponse(
                        new Source(url, null, image),
                        null,
                        new NaverResult(null, List.of()),
                        new LinkOnly(""),
                        extractError
                );
            }

            var cleaned = claude.isConfigured() ? claude.cleanProductName(rawTitle) : null;
            product = cleaned != null
                    ? new CheaperResponse.Product(cleaned.ko(), cleaned.en())
                    : new CheaperResponse.Product(rawTitle, rawTitle);
        }

        // 네이버 검색 (한국 시세)
        NaverResult naverResult;
        try {
            naverResult = naver.isConfigured()
                    ? naver.search(product.ko())
                    : new NaverResult(null, List.of());
        } catch (Exception e) {
            log.warn("Naver search failed in cheaper flow: {}", e.getMessage());
            naverResult = new NaverResult(null, List.of());
        }

        // 알리 검색 URL — 영문 키워드가 있으면 매칭률 ↑
        String aliQuery = !product.en().isBlank() ? product.en() : product.ko();
        String aliUrl = "https://www.aliexpress.com/wholesale?SearchText="
                + URLEncoder.encode(aliQuery, StandardCharsets.UTF_8);

        return new CheaperResponse(
                new Source(url, rawTitle, image),
                product,
                naverResult,
                new LinkOnly(aliUrl),
                null
        );
    }
}
