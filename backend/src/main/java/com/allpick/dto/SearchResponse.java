package com.allpick.dto;

import java.util.List;

public record SearchResponse(
        String query,
        VideoExtraction extractedFromVideo,
        Results results
) {
    public record VideoExtraction(String videoTitle, String videoThumbnail, String channelTitle, List<Product> products) {}

    public record Product(String ko, String en) {}

    public record Results(
            NaverResult naver,
            LinkOnly coupang,
            LinkOnly aliexpress,
            LinkOnly danggn,
            LinkOnly bunjang
    ) {}

    public record NaverResult(NaverItem lowest, List<NaverItem> items) {}

    public record NaverItem(
            String title,
            int price,
            String url,
            String mallName,
            String image
    ) {}

    public record LinkOnly(String searchUrl) {}
}
