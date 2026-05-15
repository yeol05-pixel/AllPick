package com.allpick.service.youtube;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class YouTubeClient {

    private static final String VIDEOS_ENDPOINT = "https://www.googleapis.com/youtube/v3/videos";
    private static final String SEARCH_ENDPOINT = "https://www.googleapis.com/youtube/v3/search";

    // youtu.be/ID, youtube.com/watch?v=ID, youtube.com/shorts/ID, youtube.com/embed/ID
    private static final Pattern VIDEO_ID = Pattern.compile(
            "(?:youtu\\.be/|youtube\\.com/(?:watch\\?v=|shorts/|embed/))([A-Za-z0-9_-]{11})"
    );

    private final RestClient http = RestClient.create();
    private final String apiKey;

    public YouTubeClient(@Value("${youtube.api-key:}") String apiKey) {
        this.apiKey = apiKey;
    }

    public boolean isConfigured() {
        return !apiKey.isBlank();
    }

    public static String extractVideoId(String url) {
        if (url == null) return null;
        Matcher m = VIDEO_ID.matcher(url);
        return m.find() ? m.group(1) : null;
    }

    public Video fetch(String videoUrl) {
        String id = extractVideoId(videoUrl);
        if (id == null) {
            throw new IllegalArgumentException("YouTube URL에서 video ID를 추출하지 못했습니다: " + videoUrl);
        }
        List<Video> videos = fetchByIds(List.of(id));
        if (videos.isEmpty()) {
            throw new IllegalStateException("YouTube 영상을 찾을 수 없습니다: " + id);
        }
        return videos.get(0);
    }

    /** Search YouTube and return full Video records (title + full description) in one batch. */
    public List<Video> searchVideos(String query, int maxResults) {
        String searchUrl = UriComponentsBuilder.fromUriString(SEARCH_ENDPOINT)
                .queryParam("part", "snippet")
                .queryParam("type", "video")
                .queryParam("maxResults", maxResults)
                .queryParam("q", query)
                .queryParam("relevanceLanguage", "ko")
                .queryParam("key", apiKey)
                .build()
                .toUriString();

        SearchResponse search = http.get().uri(searchUrl).retrieve().body(SearchResponse.class);
        if (search == null || search.items() == null || search.items().isEmpty()) {
            return List.of();
        }
        List<String> ids = search.items().stream()
                .map(SearchItem::id)
                .filter(java.util.Objects::nonNull)
                .map(SearchId::videoId)
                .filter(s -> s != null && !s.isBlank())
                .toList();
        if (ids.isEmpty()) return List.of();
        return fetchByIds(ids);
    }

    private List<Video> fetchByIds(List<String> ids) {
        String url = UriComponentsBuilder.fromUriString(VIDEOS_ENDPOINT)
                .queryParam("part", "snippet")
                .queryParam("id", String.join(",", ids))
                .queryParam("key", apiKey)
                .build()
                .toUriString();

        ApiResponse body = http.get().uri(url).retrieve().body(ApiResponse.class);
        if (body == null || body.items() == null) return List.of();
        return body.items().stream()
                .map(it -> new Video(it.id(), it.snippet().title(),
                        it.snippet().description(), it.snippet().channelTitle()))
                .toList();
    }

    public record Video(String id, String title, String description, String channel) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ApiResponse(List<Item> items) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Item(String id, Snippet snippet) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Snippet(String title, String description, String channelTitle) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SearchResponse(List<SearchItem> items) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SearchItem(SearchId id) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SearchId(String videoId) {}
}
