package com.depositcock.band;

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.depositcock.band.BandModels.Band;
import com.depositcock.band.BandModels.Comment;
import com.depositcock.band.BandModels.Page;
import com.depositcock.band.BandModels.Post;
import com.depositcock.band.BandModels.Profile;

/**
 * 밴드 Open API 중 입금콕이 쓰는 것 (docs/v2/design.md 8장). 실패하면 BandApiException.
 * 실제 구현은 BandHttpClient (호출 간격을 지킴). 테스트는 가짜 구현으로 바꾼다.
 * nextParams: 앞 페이지 응답의 next_params (처음 페이지는 null)
 */
public interface BandApi {

    /** GET /v2/profile. bandKey 를 넣으면 그 밴드의 프로필 (8-7) */
    Profile profile(String token, String bandKey);

    /** GET /v2.1/bands (8-6) */
    List<Band> bands(String token);

    /** GET /v2/band/posts, 최신순 (8-2) */
    Page<Post> posts(String token, String bandKey, Map<String, String> nextParams);

    /** GET /v2.1/band/post (8-10) */
    Post post(String token, String bandKey, String postKey);

    /** GET /v2/band/post/comments, 생성순 (8-4) */
    Page<Comment> comments(String token, String bandKey, String postKey, Map<String, String> nextParams);

    /** POST /v2/band/post/comment/create (8-3) */
    void createComment(String token, String bandKey, String postKey, String body);

    /** POST /v2/band/post/comment/remove (8-9). 같은 Client ID 로 단 댓글만 지울 수 있다 */
    void removeComment(String token, String bandKey, String postKey, String commentKey);

    /** GET /v2/band/permissions (8-8). 가진 권한만 돌려준다 */
    Set<String> permissions(String token, String bandKey, Set<String> wanted);
}
