package com.allpick.dto;

import com.allpick.dto.SearchResponse.LinkOnly;
import com.allpick.dto.SearchResponse.NaverResult;

public record CheaperResponse(
        Source source,
        Product product,
        NaverResult naver,
        LinkOnly aliexpress,
        String extractError
) {
    /** 원본 페이지 정보 (스크래핑 성공 시) */
    public record Source(String url, String rawTitle, String image) {}

    public record Product(String ko, String en) {}
}
