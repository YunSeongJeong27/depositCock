package com.depositcock.band;

import java.util.regex.Pattern;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * 밴드 본문의 태그 정리 (8-2·8-4·8-10). 밴드는 본문 안에 소환 태그 <band:refer …>이름</band:refer>,
 * 해시태그 <band:hashtag>#food</band:hashtag>, 첨부 <band:attachment … /> 를 넣어 준다.
 * 가이드 문구 "html 태그가 포함될 경우 이스케이프 처리되어 있습니다" → &lt; 같은 글자도 되돌린다.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class BandText {

    private static final Pattern SELF_CLOSING = Pattern.compile("<band:[a-zA-Z_]+[^>]*/>");
    private static final Pattern OPEN_OR_CLOSE = Pattern.compile("</?band:[a-zA-Z_]+[^>]*>");

    /** 태그를 지우고 안쪽 글자(이름·해시태그)는 남긴다 */
    public static String plain(String content) {
        if (content == null) {
            return "";
        }
        String text = SELF_CLOSING.matcher(content).replaceAll(" ");
        text = OPEN_OR_CLOSE.matcher(text).replaceAll("");
        return unescape(text).trim();
    }

    static String unescape(String text) {
        return text.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
                .replace("&nbsp;", " ").replace("&amp;", "&");
    }

    /** 글 본문 앞부분 (목록 표시용) */
    public static String summary(String content, int max) {
        String text = plain(content).replaceAll("\\s+", " ").trim();
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }

    /** 글 본문 첫 줄 (공구 제목 처음 값) */
    public static String firstLine(String content, int max) {
        String text = plain(content);
        for (String line : text.split("\\R")) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
            }
        }
        return "";
    }
}
