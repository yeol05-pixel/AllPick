package com.allpick.service;

import com.allpick.dto.SearchResponse.Product;
import com.allpick.dto.TournamentBuildResponse;
import com.allpick.dto.TournamentBuildResponse.Participant;
import com.allpick.service.llm.ClaudeClient;
import com.allpick.service.naver.NaverShoppingClient;
import com.allpick.service.youtube.YouTubeClient;
import com.allpick.service.youtube.YouTubeClient.Video;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class TournamentService {

    private static final Logger log = LoggerFactory.getLogger(TournamentService.class);
    private static final List<Integer> ALLOWED_SIZES = List.of(8, 16);

    private final YouTubeClient youtube;
    private final ClaudeClient claude;
    private final NaverShoppingClient naver;

    public TournamentService(YouTubeClient youtube, ClaudeClient claude, NaverShoppingClient naver) {
        this.youtube = youtube;
        this.claude = claude;
        this.naver = naver;
    }

    public TournamentBuildResponse build(String category, int requestedSize) {
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("카테고리를 입력해주세요");
        }
        if (!youtube.isConfigured() || !claude.isConfigured()) {
            throw new IllegalStateException("YouTube/Anthropic API 키가 설정되지 않았습니다");
        }
        int size = ALLOWED_SIZES.contains(requestedSize) ? requestedSize : 16;

        // 1. YouTube에서 추천 영상 검색 — 크기에 맞게 동영상 수 확보 (YouTube max=50)
        int videoCount = Math.min(50, Math.max(10, size));
        List<Video> videos = youtube.searchVideos(category + " 추천", videoCount);
        if (videos.isEmpty()) {
            throw new IllegalStateException("'" + category + "'에 대한 추천 영상을 찾지 못했습니다");
        }

        // 2. 각 영상에서 Claude로 상품 추출 (병렬)
        List<Product> allExtracted = extractProductsParallel(videos);

        // 3. 중복 제거 + 언급 횟수로 정렬
        LinkedHashMap<String, Counted> grouped = new LinkedHashMap<>();
        for (Product p : allExtracted) {
            String key = normalize(p.ko());
            if (key.isBlank()) continue;
            Counted existing = grouped.get(key);
            if (existing == null) {
                grouped.put(key, new Counted(p, 1));
            } else {
                existing.count++;
            }
        }

        if (grouped.isEmpty()) {
            throw new IllegalStateException("영상에서 상품을 추출하지 못했습니다");
        }

        List<Counted> ranked = new ArrayList<>(grouped.values());
        ranked.sort((a, b) -> Integer.compare(b.count, a.count));

        // 요청한 크기만큼 정확히 확보해야 함
        if (ranked.size() < size) {
            throw new IllegalStateException(
                    "'%s' 카테고리에서 %d개를 채우지 못했습니다 (현재 %d개). 더 인기 있는 카테고리로 시도하거나 작은 크기를 선택해주세요."
                            .formatted(category, size, ranked.size())
            );
        }

        // 4. 이미지 우선순위 선정 — 버퍼만큼 이미지 조회 후 이미지 있는 제품 우선
        int bufferSize = Math.min(ranked.size(), size * 2);
        List<Counted> candidates = ranked.subList(0, bufferSize);
        List<Participant> all = fetchImagesParallel(candidates);

        List<Participant> withImage = all.stream().filter(p -> p.image() != null).toList();
        List<Participant> withoutImage = all.stream().filter(p -> p.image() == null).toList();

        List<Participant> participants = new ArrayList<>();
        participants.addAll(withImage);
        if (participants.size() < size) {
            participants.addAll(withoutImage);
        }
        participants = new ArrayList<>(participants.subList(0, size));

        // 5. 셔플로 대진 무작위화
        Collections.shuffle(participants, new Random());

        return new TournamentBuildResponse(category, size, participants, videos.size());
    }

    private List<Product> extractProductsParallel(List<Video> videos) {
        ExecutorService exec = Executors.newFixedThreadPool(Math.min(videos.size(), 8));
        try {
            List<CompletableFuture<List<Product>>> futures = videos.stream()
                    .map(v -> CompletableFuture.supplyAsync(() -> {
                        try {
                            return claude.extractProducts(v.title(), v.description());
                        } catch (Exception e) {
                            log.warn("Extract failed for video {}: {}", v.id(), e.getMessage());
                            return List.<Product>of();
                        }
                    }, exec))
                    .toList();
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
            List<Product> out = new ArrayList<>();
            for (CompletableFuture<List<Product>> f : futures) out.addAll(f.join());
            return out;
        } finally {
            exec.shutdown();
        }
    }

    // 네이버 검색 API rate limit (10 req/s) — 동시성 3으로 제한
    private List<Participant> fetchImagesParallel(List<Counted> items) {
        ExecutorService exec = Executors.newFixedThreadPool(3);
        try {
            List<CompletableFuture<Participant>> futures = items.stream()
                    .map(c -> CompletableFuture.supplyAsync(() -> {
                        String image = null;
                        try {
                            image = naver.findProductImage(c.product.ko());
                        } catch (Exception e) {
                            log.warn("Image fetch failed for {}: {}", c.product.ko(), e.getMessage());
                        }
                        return new Participant(c.product.ko(), c.product.en(), image, c.count);
                    }, exec))
                    .toList();
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
            return futures.stream().map(CompletableFuture::join).toList();
        } finally {
            exec.shutdown();
        }
    }

    private static String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase().replaceAll("\\s+", " ");
    }

    private static class Counted {
        final Product product;
        int count;
        Counted(Product p, int c) { this.product = p; this.count = c; }
    }
}
