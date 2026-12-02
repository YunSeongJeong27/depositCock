package com.depositcock.commentorder;

import java.util.List;
import java.util.Set;

/**
 * 댓글 하나의 해석 결과 (13-5-2).
 *
 * @param type           ORDER / CANCEL / NOT_ORDER / REVIEW(판매자 확인)
 * @param items          ORDER: 주문 상품·수량. REVIEW: 추정한 것 (못 정했으면 빈 목록)
 * @param cancelProducts CANCEL: 취소할 상품 (빈 집합이면 그 구매자 주문 전체)
 * @param memo           수량·상품 문구를 뺀 나머지 말 (예: 7시 이후 픽업)
 * @param reviewReason   REVIEW 인 이유
 */
public record CommentParse(ParseType type, List<CommentItem> items, Set<Long> cancelProducts, String memo,
                           String reviewReason) {

    static CommentParse order(List<CommentItem> items, String memo) {
        return new CommentParse(ParseType.ORDER, items, Set.of(), memo, null);
    }

    static CommentParse review(List<CommentItem> estimate, String memo, String reason) {
        return new CommentParse(ParseType.REVIEW, estimate, Set.of(), memo, reason);
    }

    static CommentParse cancel(Set<Long> products, String memo) {
        return new CommentParse(ParseType.CANCEL, List.of(), products, memo, null);
    }

    static CommentParse notOrder(String memo) {
        return new CommentParse(ParseType.NOT_ORDER, List.of(), Set.of(), memo, null);
    }
}
