package com.depositcock.commentorder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OrderAggregatorTest {

    static final CatalogProduct PAPRIKA = new CatalogProduct(1L, 1, "파프리카", null, List.of("파프리카"));
    static final CommentParser ONE = CommentParser.of(List.of(PAPRIKA), true);

    static OrderAggregator.Input in(String name, String content, int minute) {
        return new OrderAggregator.Input("n:" + name, name, LocalDateTime.of(2026, 12, 2, 10, minute), ONE.parse(content));
    }

    /** v1 기대 결과 픽스처 (파프리카 공구, 1,900원): 구매자 7명, 7개. "205-1205" 메모 = "7시이후 픽업" (공구장 댓글은 미리 뺌) */
    @Test
    void paprikaFixture() {
        List<OrderAggregator.CustomerTotal> totals = OrderAggregator.aggregate(List.of(
                in("꼭지맘 217-1505", "1", 1),
                in("205-1205", "1 7시이후 픽업", 2),
                in("망고맘", "1", 3),
                in("쏠", "1", 4),
                in("신한화", "1", 5),
                in("캐파101동", "1", 6),
                in("신지", "1", 7)));
        assertThat(totals).hasSize(7);
        assertThat(totals.stream().mapToInt(OrderAggregator.CustomerTotal::totalQuantity).sum() * 1900).isEqualTo(13300);
        assertThat(totals.stream().filter(t -> t.authorName().equals("205-1205")).findFirst().orElseThrow().memo())
                .isEqualTo("7시이후 픽업");
    }

    @Test
    void cancelThenReorderAndReview() {
        List<OrderAggregator.CustomerTotal> totals = OrderAggregator.aggregate(List.of(
                in("A", "2", 1),
                in("A", "취소요", 2),
                in("A", "1", 3),
                in("B", "한박스요", 4),
                in("D", "안녕하세요", 5),
                in("E", "3", 6),
                in("E", "취소", 7)));
        assertThat(totals).extracting(OrderAggregator.CustomerTotal::authorName).containsExactly("A", "B", "E");
        assertThat(totals.get(0).items()).isEqualTo(Map.of(1L, 1));
        assertThat(totals.get(0).firstOrderAt().getMinute()).isEqualTo(1);
        assertThat(totals.get(0).lastChangeAt().getMinute()).isEqualTo(3);
        assertThat(totals.get(1).items()).isEmpty();
        assertThat(totals.get(1).needsReview()).isTrue();
        assertThat(totals.get(2).items()).isEmpty(); // 주문 후 취소: 주문이 있었으면 취소로 반영돼야 하므로 남긴다
    }

    @Test
    void cancelOneProductOnly() {
        CommentParser crabs = CommentParserTest.CRABS;
        List<OrderAggregator.CustomerTotal> totals = OrderAggregator.aggregate(List.of(
                new OrderAggregator.Input("u:a", "A", LocalDateTime.now(), crabs.parse("1번 2개 2번 1개")),
                new OrderAggregator.Input("u:a", "A", LocalDateTime.now(), crabs.parse("1번 취소요"))));
        assertThat(totals.get(0).items()).isEqualTo(Map.of(2L, 1));
    }
}
