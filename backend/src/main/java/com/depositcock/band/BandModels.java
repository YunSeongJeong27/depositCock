package com.depositcock.band;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** 밴드 API 응답에서 입금콕이 쓰는 값만 담은 모양 (docs/v2/design.md 8장) */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class BandModels {

    /** 사용자 정보 조회 (8-7) */
    public record Profile(String userKey, String name, String profileImageUrl) {
    }

    /** 밴드 목록 조회 (8-6) */
    public record Band(String bandKey, String name, String coverUrl, Integer memberCount) {
    }

    /** 글·댓글 작성자. userKey 는 응답에 없을 수 있다 (8-4 응답 예시에는 없음, 10-1) */
    public record Author(String userKey, String name, String description, String role) {
    }

    /** 글 목록·글 상세 (8-2·8-10). content 는 밴드가 준 그대로 (태그 포함) */
    public record Post(String postKey, String bandKey, String content, Author author, Integer commentCount,
                       LocalDateTime createdAt) {
    }

    /** 댓글 목록 (8-4). content 는 밴드가 준 그대로 (태그 포함) */
    public record Comment(String commentKey, String content, Author author, LocalDateTime createdAt) {
    }

    /**
     * 목록 한 페이지. nextParams 는 다음 페이지 호출에 그대로 넘기는 값 (access_token 이 들어 있으니 화면·로그에 내보내지 않는다).
     * 마지막 페이지면 null
     */
    public record Page<T>(List<T> items, Map<String, String> nextParams) {
    }
}
