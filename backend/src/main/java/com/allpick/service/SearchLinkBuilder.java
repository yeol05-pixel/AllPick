package com.allpick.service;

import com.allpick.dto.SearchResponse.LinkOnly;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Component
public class SearchLinkBuilder {

    public LinkOnly aliexpress(String query) {
        return new LinkOnly("https://www.aliexpress.com/wholesale?SearchText=" + encode(query));
    }

    public LinkOnly coupang(String query) {
        return new LinkOnly("https://www.coupang.com/np/search?q=" + encode(query));
    }

    public LinkOnly danggn(String query) {
        return new LinkOnly("https://www.daangn.com/kr/buy-sell/?search=" + encode(query));
    }

    public LinkOnly bunjang(String query) {
        return new LinkOnly("https://m.bunjang.co.kr/search/products?q=" + encode(query));
    }

    private String encode(String q) {
        return URLEncoder.encode(q, StandardCharsets.UTF_8);
    }
}
