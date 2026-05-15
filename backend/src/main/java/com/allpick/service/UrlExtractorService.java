package com.allpick.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class UrlExtractorService {

    private static final Logger log = LoggerFactory.getLogger(UrlExtractorService.class);

    private static final String UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

    // og:title 또는 twitter:title 또는 <title>
    private static final Pattern OG_TITLE = Pattern.compile(
            "<meta\\s+[^>]*?property=[\"']og:title[\"'][^>]*?content=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern OG_IMAGE = Pattern.compile(
            "<meta\\s+[^>]*?property=[\"']og:image[\"'][^>]*?content=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern TWITTER_TITLE = Pattern.compile(
            "<meta\\s+[^>]*?name=[\"']twitter:title[\"'][^>]*?content=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern HTML_TITLE = Pattern.compile(
            "<title>([^<]+)</title>", Pattern.CASE_INSENSITIVE);

    private final RestClient http = RestClient.create();

    /** URL의 HTML을 받아 og:title / og:image / 페이지 title을 시도해 반환. 실패 시 모두 null. */
    public Extraction extract(String url) {
        if (url == null || url.isBlank()) return new Extraction(null, null, "URL이 비어 있습니다");
        try {
            String html = http.get()
                    .uri(java.net.URI.create(url))
                    .header("User-Agent", UA)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "ko-KR,ko;q=0.9,en;q=0.8")
                    .retrieve()
                    .body(String.class);

            if (html == null || html.isBlank()) {
                return new Extraction(null, null, "응답이 비어 있습니다");
            }

            String title = firstGroup(OG_TITLE, html);
            if (title == null) title = firstGroup(TWITTER_TITLE, html);
            if (title == null) title = firstGroup(HTML_TITLE, html);
            String image = firstGroup(OG_IMAGE, html);

            if (title == null) {
                return new Extraction(null, image, "페이지에서 제목을 찾지 못했습니다");
            }
            return new Extraction(decodeEntities(title.trim()), image, null);
        } catch (Exception e) {
            log.warn("URL extraction failed for {}: {}", url, e.getMessage());
            String reason = e.getMessage();
            if (reason != null && (reason.contains("403") || reason.contains("418") || reason.contains("429"))) {
                reason = "해당 사이트가 자동 접근을 차단하고 있어 정보를 가져올 수 없습니다";
            }
            return new Extraction(null, null, reason);
        }
    }

    private static String firstGroup(Pattern p, String s) {
        Matcher m = p.matcher(s);
        return m.find() ? m.group(1) : null;
    }

    private static String decodeEntities(String s) {
        return s.replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&nbsp;", " ");
    }

    public record Extraction(String title, String image, String error) {
        public boolean ok() { return title != null && !title.isBlank(); }
    }
}
