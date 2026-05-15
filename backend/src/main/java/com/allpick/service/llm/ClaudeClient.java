package com.allpick.service.llm;

import com.allpick.dto.SearchResponse.Product;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Component
public class ClaudeClient {

    private static final Logger log = LoggerFactory.getLogger(ClaudeClient.class);
    private static final String ENDPOINT = "https://api.anthropic.com/v1/messages";
    private static final String MODEL = "claude-haiku-4-5-20251001";

    private final RestClient http = RestClient.create();
    private final ObjectMapper mapper = JsonMapper.builder().build();
    private final String apiKey;

    public ClaudeClient(@Value("${anthropic.api-key:}") String apiKey) {
        this.apiKey = apiKey;
    }

    public boolean isConfigured() {
        return !apiKey.isBlank();
    }

    /** 쇼핑몰 상품 페이지 raw title을 검색용 깔끔한 상품명으로 정제. */
    public Product cleanProductName(String rawTitle) {
        if (rawTitle == null || rawTitle.isBlank()) return null;

        String prompt = """
                다음은 한국 쇼핑몰의 상품 페이지 제목입니다.
                광고/마케팅 문구(예: "쿠팡!", "사은품", "무료배송", "할인"), 옵션·수량 표기, 판매처 이름, 이모지를 모두 제거하고
                알리익스프레스에서 검색할 수 있는 핵심 상품명만 추출하세요.

                제목: %s

                JSON으로만 응답하세요. 형식:
                {"ko": "한국어 상품명", "en": "English product name"}

                규칙:
                - 가능한 한 모델명/모델번호 포함
                - 영어가 어울리지 않는 한국 한정 상품이면 ko를 그대로 한 번 더 en에 넣어도 됨
                - 알리에서 검색이 잘 되도록 영어 표기는 정확하게 (예: "Galaxy Buds3 Pro", "Sony WH-1000XM5")
                """.formatted(truncate(rawTitle, 500));

        Map<String, Object> reqBody = Map.of(
                "model", MODEL,
                "max_tokens", 256,
                "messages", List.of(Map.of("role", "user", "content", prompt))
        );

        try {
            Response body = http.post()
                    .uri(ENDPOINT)
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", "2023-06-01")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(reqBody)
                    .retrieve()
                    .body(Response.class);
            if (body == null || body.content() == null || body.content().isEmpty()) return null;
            String text = body.content().get(0).text();
            int start = text.indexOf('{');
            int end = text.lastIndexOf('}');
            if (start < 0 || end <= start) return null;
            JsonNode node = mapper.readTree(text.substring(start, end + 1));
            String ko = node.path("ko").asString("").trim();
            String en = node.path("en").asString("").trim();
            if (ko.isBlank() && en.isBlank()) return null;
            if (ko.isBlank()) ko = en;
            if (en.isBlank()) en = ko;
            return new Product(ko, en);
        } catch (Exception e) {
            log.warn("cleanProductName failed: {}", e.getMessage());
            return null;
        }
    }

    public List<Product> extractProducts(String videoTitle, String videoDescription) {
        String prompt = """
                다음 유튜브 영상의 제목과 설명에서 리뷰/소개되는 핵심 상품을 추출해주세요.
                각 상품에 대해 한국어 표기와 영어 표기를 모두 제공해주세요.
                광고/이벤트성 문구나 채널 홍보는 제외하고, 가능하면 정확한 모델명/모델번호를 포함하세요.
                상품이 명확하지 않으면 빈 배열을 반환하세요.

                제목: %s

                설명:
                %s

                JSON으로만 응답하세요. 다른 텍스트는 절대 포함하지 마세요.
                형식: {"products": [{"ko": "한국어 표기", "en": "English name"}, ...]}

                규칙:
                - ko: 한국에서 흔히 쓰이는 한글 이름. 예: "갤럭시 S26+", "아이폰 15 프로 맥스", "LG 스탠바이미 2 Max"
                - en: 정확한 영문 모델명. 예: "Galaxy S26+", "iPhone 15 Pro Max", "LG StanByME 2 Max"
                - 한쪽 표기가 없거나 동일하면 같은 값으로 채워주세요 (빈 문자열 금지)
                - 가능한 한 모델번호 포함
                """.formatted(videoTitle, truncate(videoDescription, 4000));

        Map<String, Object> reqBody = Map.of(
                "model", MODEL,
                "max_tokens", 1024,
                "messages", List.of(Map.of("role", "user", "content", prompt))
        );

        Response body = http.post()
                .uri(ENDPOINT)
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .contentType(MediaType.APPLICATION_JSON)
                .body(reqBody)
                .retrieve()
                .body(Response.class);

        if (body == null || body.content() == null || body.content().isEmpty()) {
            return List.of();
        }
        String text = body.content().get(0).text();
        return parseProducts(text);
    }

    private List<Product> parseProducts(String text) {
        try {
            int start = text.indexOf('{');
            int end = text.lastIndexOf('}');
            if (start < 0 || end <= start) return List.of();
            JsonNode node = mapper.readTree(text.substring(start, end + 1));
            JsonNode arr = node.get("products");
            if (arr == null || !arr.isArray()) return List.of();
            List<Product> out = new java.util.ArrayList<>();
            for (JsonNode el : arr) {
                String ko = el.path("ko").asString("").trim();
                String en = el.path("en").asString("").trim();
                if (ko.isBlank() && en.isBlank()) continue;
                if (ko.isBlank()) ko = en;
                if (en.isBlank()) en = ko;
                out.add(new Product(ko, en));
            }
            return out;
        } catch (Exception e) {
            log.warn("Failed to parse Claude response as JSON: {}", text, e);
            return List.of();
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) : s;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(List<Content> content) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Content(String type, String text) {}
}
