package com.depositcock.band;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.depositcock.band.BandModels.Band;
import com.depositcock.band.BandModels.Page;
import com.depositcock.band.BandModels.Post;
import com.depositcock.common.ApiException;
import com.depositcock.common.ErrorCode;
import com.depositcock.groupbuy.GroupBuy;
import com.depositcock.groupbuy.GroupBuyRepository;
import com.depositcock.settings.Settings;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 공구 등록 화면용: 밴드 목록, 글 목록 (8-2·8-6).
 * 다음 페이지 정보(next_params)에는 토큰이 들어 있어서 화면에는 토큰을 뺀 값만 보낸다 (cursor)
 */
@RestController
@RequestMapping("/api/band")
@RequiredArgsConstructor
public class BandController {

    private final BandApi bandApi;
    private final Settings settings;
    private final GroupBuyRepository groupBuyRepository;
    private final ObjectMapper mapper;

    /**
     * @param registeredGroupBuyId 이 글로 이미 등록한 공구 (없으면 null)
     */
    public record PostView(String postKey, String bandKey, String title, String summary, String authorName,
                           Integer commentCount, LocalDateTime createdAt, Long registeredGroupBuyId) {
    }

    public record PostsResponse(List<PostView> posts, String cursor) {
    }

    @GetMapping("/bands")
    public List<Band> bands() {
        return bandApi.bands(token());
    }

    @GetMapping("/bands/{bandKey}/posts")
    public PostsResponse posts(@PathVariable String bandKey, @RequestParam(required = false) String cursor) {
        Page<Post> page = bandApi.posts(token(), bandKey, decode(cursor));
        Map<String, Long> registered = new LinkedHashMap<>();
        groupBuyRepository.findAllByOrderByIdDesc().stream().filter(g -> g.getBandKey().equals(bandKey))
                .forEach(g -> registered.put(g.getPostKey(), g.getId()));
        List<PostView> posts = page.items().stream()
                .map(p -> new PostView(p.postKey(), p.bandKey(), BandText.firstLine(p.content(), 100),
                        BandText.summary(p.content(), 300), p.author() == null ? null : p.author().name(), p.commentCount(),
                        p.createdAt(), registered.get(p.postKey())))
                .toList();
        return new PostsResponse(posts, encode(page.nextParams()));
    }

    private String token() {
        return settings.bandToken().orElseThrow(() -> new ApiException(ErrorCode.BAND_TOKEN_REQUIRED));
    }

    /** next_params 에서 토큰을 빼고 화면에 줄 값으로 */
    private String encode(Map<String, String> nextParams) {
        if (nextParams == null) {
            return null;
        }
        Map<String, String> safe = new LinkedHashMap<>(nextParams);
        safe.remove("access_token");
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mapper.writeValueAsBytes(safe));
        } catch (Exception e) {
            return null;
        }
    }

    private Map<String, String> decode(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }
        try {
            String json = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            return mapper.readValue(json, new TypeReference<LinkedHashMap<String, String>>() { });
        } catch (Exception e) {
            throw new ApiException(ErrorCode.BAND_CURSOR_INVALID);
        }
    }

    @SuppressWarnings("unused")
    private static boolean isRegistered(GroupBuy g, String postKey) {
        return g.getPostKey().equals(postKey);
    }
}
