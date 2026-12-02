package com.depositcock.commentorder;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 여러 상품 댓글 해석 (docs/v2/design.md 13-5-2). 상품은 2026-12-02 사용자 예시 그대로:
 * 1. 양념게장 1.5KG, 2. 간장게장 1.5KG, 3. 양념게장 3KG. 자동 인식 문구는 사용자 예시 "양념게장 / 양념개장 / 1번 / 양게 / 양개".
 */
class CommentParserTest {

    static final CatalogProduct P1 = new CatalogProduct(1L, 1, "양념게장", ProductSize.parse("1.5KG"),
            List.of("양념게장", "양념개장", "양게", "양개"));
    static final CatalogProduct P2 = new CatalogProduct(2L, 2, "간장게장", ProductSize.parse("1.5KG"),
            List.of("간장게장", "간장", "간게"));
    static final CatalogProduct P3 = new CatalogProduct(3L, 3, "양념게장", ProductSize.parse("3KG"), List.of("양념게장"));

    static final CommentParser CRABS = CommentParser.of(List.of(P1, P2, P3), true);

    /** "상품id×수량, …" 로 비교하기 쉽게 */
    static String items(CommentParse p) {
        return p.items().stream().map(i -> i.productId() + "x" + i.quantity()).collect(Collectors.joining(","));
    }

    @ParameterizedTest(name = "{0} → {1} [{2}]")
    @CsvSource(delimiter = '|', value = {
            "1번 2개|ORDER|1x2",
            "1번 2개 2번 1개|ORDER|1x2,2x1",
            "3번 1개요|ORDER|3x1",
            "양게 2개요|ORDER|1x2",
            "양개2|ORDER|1x2",
            "양념개장 1개 입금했어요|ORDER|1x1",
            "간장1 양념개장1 이요|ORDER|2x1,1x1",
            "간장 게장 2 개|ORDER|2x2",
            "양념게장 3kg|ORDER|3x1",
            "양념게장 3키로 2개|ORDER|3x2",
            "양념게장 1.5키로 2개|ORDER|1x2",
            "간장 3kg|ORDER|2x2",
            "간장 3KG 1번 1개|ORDER|2x2,1x1",
            "1번  2 개 부탁드려요~|ORDER|1x2",
            "1번 1개 1번 2개|ORDER|1x3",
    })
    void orders(String content, ParseType type, String expected) {
        CommentParse p = CRABS.parse(content);
        assertThat(p.type()).as(content).isEqualTo(type);
        assertThat(items(p)).as(content).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} → REVIEW ({1})")
    @CsvSource(delimiter = '|', value = {
            "양념게장 2개|어느 상품인지 모름",
            "2개요|상품 문구를 찾지 못함",
            "11번 2개|상품 문구를 찾지 못함",
            "2번째 1개 주세요|상품 문구를 찾지 못함",
            "양념게장 2kg|용량이 맞는 상품이 없음",
            "간장 2개 변경해주세요|수정·변경 요청",
            "양개 50개|30 초과",
            "간장 한박스|한글 수량 추정",
            "양개|수량이 없음",
            "간장 3kg 2개|용량과 개수가 같이 있음",
            "1번 2개 취소|취소와 수량이 함께 있음",
            "1번 2개 3개|수량 후보가 여러 개",
    })
    void reviews(String content, String reason) {
        CommentParse p = CRABS.parse(content);
        assertThat(p.type()).as(content).isEqualTo(ParseType.REVIEW);
        assertThat(p.reviewReason()).as(content).contains(reason);
    }

    @Test
    void reviewKeepsEstimate() {
        // 수량이 없으면 1개로 추정해서 보여 준다
        assertThat(items(CRABS.parse("양개"))).isEqualTo("1x1");
        // 용량과 개수가 같이 있으면 (3kg = 1.5KG 2개) × 2 = 4개로 추정
        assertThat(items(CRABS.parse("간장 3kg 2개"))).isEqualTo("2x4");
    }

    @Test
    void cancel() {
        CommentParse one = CRABS.parse("1번 취소할게요");
        assertThat(one.type()).isEqualTo(ParseType.CANCEL);
        assertThat(one.cancelProducts()).containsExactly(1L);
        CommentParse all = CRABS.parse("취소할께요");
        assertThat(all.type()).isEqualTo(ParseType.CANCEL);
        assertThat(all.cancelProducts()).isEmpty();
        // 1번·3번 모두 "양념게장"이라 어느 것을 취소하는지 모른다
        assertThat(CRABS.parse("양념게장 취소").type()).isEqualTo(ParseType.REVIEW);
    }

    @ParameterizedTest(name = "{0} → NOT_ORDER")
    @CsvSource({"입금했어요", "감사합니다", "010-1234-5678", "8일 3시에 갈게요", "''"})
    void chat(String content) {
        assertThat(CRABS.parse(content).type()).as(content).isEqualTo(ParseType.NOT_ORDER);
    }

    @Test
    void memoKeepsOtherWords() {
        assertThat(CRABS.parse("1번 2개요 7시 이후 픽업").memo()).isEqualTo("7시 이후 픽업");
        assertThat(CRABS.parse("양념개장 1개 입금했어요").memo()).isEqualTo("입금했어요");
    }

    @Test
    void bandTagsAreRemoved() {
        CommentParse p = CRABS.parse("<band:refer user_key=\"abc\">공구장</band:refer> 2번 1개");
        assertThat(items(p)).isEqualTo("2x1");
    }

    @Test
    void numberKeywordsCanBeTurnedOff() {
        CommentParser byName = CommentParser.of(List.of(P1, P2, P3), false);
        assertThat(byName.parse("1번 2개").type()).isEqualTo(ParseType.REVIEW);
        assertThat(items(byName.parse("간장 2개"))).isEqualTo("2x2");
    }

    @Test
    void longestKeywordWins() {
        CatalogProduct a = new CatalogProduct(10L, 1, "양념", null, List.of("양념"));
        CatalogProduct b = new CatalogProduct(11L, 2, "양념게장", null, List.of("양념게장"));
        CommentParser parser = CommentParser.of(List.of(a, b), true);
        assertThat(items(parser.parse("양념게장 2개"))).isEqualTo("11x2");
        assertThat(items(parser.parse("양념 1개"))).isEqualTo("10x1");
    }

    @Test
    void sharedKeywordsAreReported() {
        Map<String, List<Integer>> shared = CommentParser.sharedKeywords(List.of(P1, P2, P3));
        assertThat(shared).containsEntry("양념게장", List.of(1, 3)).hasSize(1);
    }

    /** 상품 1개 공구: v1 규칙 그대로 + 용량 */
    @Nested
    class SingleProduct {

        final CatalogProduct paprika = new CatalogProduct(20L, 1, "파프리카", null, List.of("파프리카"));
        final CommentParser parser = CommentParser.of(List.of(paprika), true);

        @ParameterizedTest(name = "{0} → {1} {2}")
        @CsvSource(delimiter = '|', value = {
                "1|ORDER|20x1",
                "2박스요|ORDER|20x2",
                "1/1/1|ORDER|20x3",
                "파프리카 2개|ORDER|20x2",
                "1번 3개|ORDER|20x3",
                "2kg|ORDER|20x2",
                "취소할께요|CANCEL|",
                "1개 취소|REVIEW|",
                "한박스요|REVIEW|20x1",
                "입금했어요|NOT_ORDER|",
        })
        void v1Rules(String content, ParseType type, String expected) {
            CommentParse p = parser.parse(content);
            assertThat(p.type()).as(content).isEqualTo(type);
            assertThat(items(p)).as(content).isEqualTo(expected == null ? "" : expected);
        }

        @Test
        void sizeBecomesCount() {
            CatalogProduct beef = new CatalogProduct(30L, 1, "한우 차돌", ProductSize.parse("200g"), List.of("차돌"));
            CommentParser one = CommentParser.of(List.of(beef), true);
            assertThat(items(one.parse("400g"))).isEqualTo("30x2");
            assertThat(items(one.parse("200g 3팩"))).isEqualTo("30x3");
            assertThat(items(one.parse("차돌 600그램"))).isEqualTo("30x3");
            assertThat(one.parse("300g").type()).isEqualTo(ParseType.REVIEW);
        }
    }
}
