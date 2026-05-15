package com.allpick.service.naver;

import com.allpick.dto.SearchResponse.NaverItem;
import com.allpick.dto.SearchResponse.NaverResult;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Comparator;
import java.util.List;

@Component
public class NaverShoppingClient {

    private static final String ENDPOINT = "https://openapi.naver.com/v1/search/shop.json";

    private final RestClient http = RestClient.create();
    private final String clientId;
    private final String clientSecret;

    public NaverShoppingClient(
            @Value("${naver.client-id:}") String clientId,
            @Value("${naver.client-secret:}") String clientSecret
    ) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public boolean isConfigured() {
        return !clientId.isBlank() && !clientSecret.isBlank();
    }

    // 네이버 검색 API: 초당 10건 제한 → 안전하게 120ms 간격 (~8.3 req/s)
    private static final long MIN_INTERVAL_MS = 120;
    private final Object rateLock = new Object();
    private long lastCallTime = 0;

    private void throttle() {
        synchronized (rateLock) {
            long now = System.currentTimeMillis();
            long wait = MIN_INTERVAL_MS - (now - lastCallTime);
            if (wait > 0) {
                try { Thread.sleep(wait); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
            lastCallTime = System.currentTimeMillis();
        }
    }

    private static final int MIN_PRICE = 500;
    // 제목 기반 제외 키워드 — 대여/렌탈/구독/할부는 새제품 일시불 가격 비교에 부적합
    private static final java.util.regex.Pattern EXCLUDE_TITLE =
            java.util.regex.Pattern.compile("(?i)\\[?대여\\]?|\\[?렌탈\\]?|중고|구독|\\d+\\s*개월|약정|렌트");
    // 토너먼트 이미지용 — 액세서리/교체품/소모품 제외 (본품 이미지 확보 목적)
    private static final java.util.regex.Pattern ACCESSORY_TITLE =
            java.util.regex.Pattern.compile(
                    "(?i)\\[?호환\\]?|교체용|교체품|소모품|부속품|부품|보호필름|액정필름|" +
                    "케이스|커버|파우치|이어팁|이어캡|이어후크|이어패드|이어\\s*쿠션|" +
                    "헤드밴드|헤드패드|폼\\s*쿠션|폼\\s*패드|쿠션\\s*패드|메모리폼|스폰지|" +
                    "충전\\s*케이블|어댑터|거치대|받침대|행거|스탠드|보관함|" +
                    "스킨|스티커"
            );

    public NaverResult search(String query) {
        throttle();
        // sort=asc는 미끼가만 상위에 몰리므로 sim(연관도)로 넓게 받아 코드에서 정렬
        String url = UriComponentsBuilder.fromUriString(ENDPOINT)
                .queryParam("query", query)
                .queryParam("display", 100)
                .queryParam("sort", "sim")
                .build()
                .toUriString();

        ShopResponse body = http.get()
                .uri(url)
                .header("X-Naver-Client-Id", clientId)
                .header("X-Naver-Client-Secret", clientSecret)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(ShopResponse.class);

        if (body == null || body.items() == null || body.items().isEmpty()) {
            return new NaverResult(null, List.of());
        }

        List<NaverItem> filtered = body.items().stream()
                .map(NaverShoppingClient::toItem)
                .filter(it -> it.price() >= MIN_PRICE)
                .filter(it -> !EXCLUDE_TITLE.matcher(it.title()).find())
                .sorted(Comparator.comparingInt(NaverItem::price))
                .toList();

        List<NaverItem> items = removeLowOutliers(filtered).stream()
                .limit(15)
                .toList();

        if (items.isEmpty()) {
            return new NaverResult(null, List.of());
        }

        return new NaverResult(items.get(0), items);
    }

    /**
     * 토너먼트용: 네이버 쇼핑 "인기순"에 가까운 본품 이미지 1장 반환.
     * productType=1(가격비교 매칭, 웹사이트 인기순 상위) 우선 → 액세서리/대여/저가 제외.
     */
    public String findProductImage(String query) {
        throttle();
        String url = UriComponentsBuilder.fromUriString(ENDPOINT)
                .queryParam("query", query)
                .queryParam("display", 30)
                .queryParam("sort", "sim")
                .build()
                .toUriString();

        ShopResponse body = http.get()
                .uri(url)
                .header("X-Naver-Client-Id", clientId)
                .header("X-Naver-Client-Secret", clientSecret)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(ShopResponse.class);

        if (body == null || body.items() == null || body.items().isEmpty()) return null;

        List<ShopItem> candidates = body.items().stream()
                .filter(it -> parseInt(it.lprice()) >= MIN_PRICE)
                .filter(it -> !EXCLUDE_TITLE.matcher(stripHtml(it.title())).find())
                .filter(it -> !ACCESSORY_TITLE.matcher(stripHtml(it.title())).find())
                .toList();

        if (candidates.isEmpty()) return null;

        // productType: 1=가격비교 매칭(인기 대표상품), 3=가격비교 가능, 2=일반, etc.
        return candidates.stream()
                .sorted(Comparator.comparingInt(NaverShoppingClient::productTypeRank))
                .findFirst()
                .map(ShopItem::image)
                .orElse(null);
    }

    private static int productTypeRank(ShopItem it) {
        String t = it.productType();
        if ("1".equals(t)) return 0;
        if ("3".equals(t)) return 1;
        if ("2".equals(t)) return 2;
        return 3;
    }

    // 가격 정렬된 리스트에서 중앙값의 10% 미만은 outlier로 제거 (구독료/할부 잔재)
    private static List<NaverItem> removeLowOutliers(List<NaverItem> sortedByPrice) {
        if (sortedByPrice.size() < 5) return sortedByPrice;
        int median = sortedByPrice.get(sortedByPrice.size() / 2).price();
        int threshold = median / 10;
        return sortedByPrice.stream().filter(it -> it.price() >= threshold).toList();
    }

    private static NaverItem toItem(ShopItem it) {
        return new NaverItem(
                stripHtml(it.title()),
                parseInt(it.lprice()),
                it.link(),
                it.mallName(),
                it.image()
        );
    }

    private static String stripHtml(String s) {
        return s == null ? "" : s.replaceAll("<[^>]+>", "");
    }

    private static int parseInt(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return 0; }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ShopResponse(int total, List<ShopItem> items) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ShopItem(String title, String link, String image, String lprice, String mallName, String productType) {}
}
