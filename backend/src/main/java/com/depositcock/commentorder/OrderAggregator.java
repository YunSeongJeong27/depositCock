package com.depositcock.commentorder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * 구매자별 집계 (v1 규칙을 여러 상품으로 넓힘, docs/v2/design.md 13-5-3):
 * - 시간순: ORDER 는 상품별로 더함, CANCEL 은 그 상품(상품 문구가 없으면 전체)을 0 으로 (이후 새 주문은 다시 더함)
 * - REVIEW 는 판매자가 정하기 전까지 합계에서 뺀다 (needsReview 표시)
 * - 판매자·관리자 댓글은 부르는 쪽에서 미리 뺀다
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class OrderAggregator {

    /** 댓글 하나 (시간순으로 넘긴다) */
    public record Input(String customerKey, String authorName, LocalDateTime at, CommentParse parse) {
    }

    /**
     * 구매자 한 명의 합계.
     *
     * @param items        상품 id → 수량 (0 보다 큰 것만, 처음 주문한 순서)
     * @param firstOrderAt 첫 주문 댓글 시각
     * @param lastChangeAt 합계를 바꾼 마지막 댓글 시각 (주문·취소)
     * @param ordered      주문 댓글이 한 번이라도 있었는지
     */
    public record CustomerTotal(String customerKey, String authorName, Map<Long, Integer> items, boolean needsReview,
                                int reviewCount, String memo, LocalDateTime firstOrderAt, LocalDateTime lastChangeAt,
                                boolean ordered) {

        public int totalQuantity() {
            return items.values().stream().mapToInt(Integer::intValue).sum();
        }
    }

    private static final class Acc {
        final String key;
        String name;
        final Map<Long, Integer> items = new LinkedHashMap<>();
        boolean review;
        int reviewCount;
        boolean ordered;
        boolean touched;
        final List<String> memos = new ArrayList<>();
        LocalDateTime firstOrderAt;
        LocalDateTime lastChangeAt;

        Acc(String key) {
            this.key = key;
        }
    }

    public static List<CustomerTotal> aggregate(List<Input> inputs) {
        Map<String, Acc> byCustomer = new LinkedHashMap<>();
        for (Input in : inputs) {
            Acc acc = byCustomer.computeIfAbsent(in.customerKey(), Acc::new);
            acc.name = in.authorName(); // 마지막으로 본 이름
            CommentParse p = in.parse();
            switch (p.type()) {
                case ORDER -> {
                    p.items().forEach(i -> acc.items.merge(i.productId(), i.quantity(), Integer::sum));
                    acc.ordered = true;
                    acc.touched = true;
                    if (acc.firstOrderAt == null) {
                        acc.firstOrderAt = in.at();
                    }
                    acc.lastChangeAt = in.at();
                    addMemo(acc, p.memo());
                }
                case CANCEL -> {
                    if (p.cancelProducts().isEmpty()) {
                        acc.items.replaceAll((id, q) -> 0);
                    } else {
                        p.cancelProducts().forEach(id -> acc.items.computeIfPresent(id, (k, q) -> 0));
                    }
                    acc.touched = true;
                    acc.lastChangeAt = in.at();
                }
                case REVIEW -> {
                    acc.review = true;
                    acc.reviewCount++;
                    acc.touched = true;
                    addMemo(acc, p.memo());
                }
                case NOT_ORDER -> {
                    // 잡담
                }
            }
        }
        List<CustomerTotal> result = new ArrayList<>();
        for (Acc acc : byCustomer.values()) {
            if (!acc.touched) {
                continue; // 잡담만 한 사람
            }
            Map<Long, Integer> items = new LinkedHashMap<>();
            acc.items.forEach((id, q) -> {
                if (q > 0) {
                    items.put(id, q);
                }
            });
            result.add(new CustomerTotal(acc.key, acc.name, items, acc.review, acc.reviewCount,
                    String.join(" / ", acc.memos), acc.firstOrderAt, acc.lastChangeAt, acc.ordered));
        }
        return result;
    }

    private static void addMemo(Acc acc, String memo) {
        if (memo != null && !memo.isBlank() && !acc.memos.contains(memo.trim())) {
            acc.memos.add(memo.trim());
        }
    }
}
