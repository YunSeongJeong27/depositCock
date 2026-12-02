package com.depositcock.support;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import com.depositcock.band.BandApi;
import com.depositcock.band.BandApiException;
import com.depositcock.band.BandModels.Author;
import com.depositcock.band.BandModels.Band;
import com.depositcock.band.BandModels.Comment;
import com.depositcock.band.BandModels.Page;
import com.depositcock.band.BandModels.Post;
import com.depositcock.band.BandModels.Profile;

/**
 * 테스트용 밴드: 댓글·글을 직접 넣고, 확인 댓글을 달면 판매자 댓글로 목록에 생긴다 (밴드처럼).
 * 밴드 API 실제 호출은 Claude 클라우드 서버에서 막혀 있어 (docs/v2/design.md 11장) 이 가짜로 흐름을 확인한다.
 */
public class FakeBandApi implements BandApi {

    public static final String SELLER_KEY = "seller-key";
    public static final String SELLER_NAME = "공구장";

    private final Map<String, List<Comment>> comments = new LinkedHashMap<>();
    private final Map<String, List<Post>> posts = new LinkedHashMap<>();
    public final List<String[]> created = new ArrayList<>();
    public final List<String> removed = new ArrayList<>();
    public final List<String> calls = new ArrayList<>();
    private final AtomicInteger sequence = new AtomicInteger();
    public int pageSize = 0;
    public BandApiException failNext;
    public Profile profile = new Profile(SELLER_KEY, SELLER_NAME, null);
    public List<Band> bands = List.of(new Band("band-1", "우리동네 공구", null, 100));

    public synchronized void reset() {
        comments.clear();
        posts.clear();
        created.clear();
        removed.clear();
        calls.clear();
        pageSize = 0;
        failNext = null;
        profile = new Profile(SELLER_KEY, SELLER_NAME, null);
        bands = List.of(new Band("band-1", "우리동네 공구", null, 100));
    }

    /** 댓글을 단다 (구매자). 돌려준 key 로 고치거나 지울 수 있다 */
    public synchronized String comment(String postKey, String userKey, String name, String content, LocalDateTime at) {
        String key = "c" + sequence.incrementAndGet();
        comments.computeIfAbsent(postKey, k -> new ArrayList<>())
                .add(new Comment(key, content, new Author(userKey, name, null, "member"), at));
        return key;
    }

    public synchronized void edit(String postKey, String commentKey, String content) {
        List<Comment> list = comments.get(postKey);
        for (int i = 0; i < list.size(); i++) {
            Comment c = list.get(i);
            if (c.commentKey().equals(commentKey)) {
                list.set(i, new Comment(c.commentKey(), content, c.author(), c.createdAt()));
            }
        }
    }

    public synchronized void delete(String postKey, String commentKey) {
        comments.get(postKey).removeIf(c -> c.commentKey().equals(commentKey));
    }

    public synchronized void post(String bandKey, Post post) {
        posts.computeIfAbsent(bandKey, k -> new ArrayList<>()).add(post);
    }

    private void maybeFail(String call) {
        calls.add(call);
        if (failNext != null) {
            BandApiException e = failNext;
            failNext = null;
            throw e;
        }
    }

    @Override
    public synchronized Profile profile(String token, String bandKey) {
        maybeFail("profile");
        return profile;
    }

    @Override
    public synchronized List<Band> bands(String token) {
        maybeFail("bands");
        return bands;
    }

    @Override
    public synchronized Page<Post> posts(String token, String bandKey, Map<String, String> nextParams) {
        maybeFail("posts");
        return new Page<>(List.copyOf(posts.getOrDefault(bandKey, List.of())), null);
    }

    @Override
    public synchronized Post post(String token, String bandKey, String postKey) {
        maybeFail("post");
        return posts.getOrDefault(bandKey, List.of()).stream().filter(p -> p.postKey().equals(postKey)).findFirst()
                .orElseThrow(() -> BandApiException.of(60401, "not found"));
    }

    @Override
    public synchronized Page<Comment> comments(String token, String bandKey, String postKey, Map<String, String> nextParams) {
        maybeFail("comments");
        List<Comment> all = List.copyOf(comments.getOrDefault(postKey, List.of()));
        if (pageSize <= 0) {
            return new Page<>(all, null);
        }
        int from = nextParams == null ? 0 : Integer.parseInt(nextParams.get("after"));
        int to = Math.min(all.size(), from + pageSize);
        Map<String, String> next = to < all.size() ? Map.of("after", String.valueOf(to), "access_token", token) : null;
        return new Page<>(all.subList(from, to), next);
    }

    @Override
    public synchronized void createComment(String token, String bandKey, String postKey, String body) {
        maybeFail("createComment");
        created.add(new String[] {bandKey, postKey, body});
        comment(postKey, profile.userKey(), profile.name(), body, LocalDateTime.now());
    }

    @Override
    public synchronized void removeComment(String token, String bandKey, String postKey, String commentKey) {
        maybeFail("removeComment");
        removed.add(commentKey);
        delete(postKey, commentKey);
    }

    @Override
    public synchronized Set<String> permissions(String token, String bandKey, Set<String> wanted) {
        maybeFail("permissions");
        return wanted;
    }
}
