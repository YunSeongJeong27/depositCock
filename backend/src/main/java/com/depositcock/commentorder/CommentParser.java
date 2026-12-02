package com.depositcock.commentorder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.depositcock.band.BandText;

/**
 * 댓글 하나를 "어떤 상품을 몇 개"로 읽는다 (docs/v2/design.md 13-5-2, 2026-12-02 사용자 결정 Q2).
 * <pre>
 * - 상품 1개 공구: v1 규칙(CommentOrderParser) 그대로. 문구 없이 "2개"만 적어도 그 상품
 * - 상품 2개 이상: 댓글에서 자동 인식 문구(상품마다 판매자가 정함 + "N번")를 찾고,
 *   문구 바로 오른쪽부터 다음 문구 전까지에서 수량을 찾는다 (사용자 원문 "상품의 오른쪽만 보게")
 * - 문구 찾기: 띄어쓰기·영문 대소문자 무시, 긴 문구 먼저. 숫자로 시작·끝나는 문구는 앞뒤가 숫자면 안 됨 ("11번"의 "1번" X)
 * - 용량("3kg"): 그 용량의 상품이 있으면 그 상품, 없고 상품 용량의 배수면 개수로 바꿈 (3kg → 1.5KG 상품 2개)
 * - 수량·취소·수정 말·0 또는 30 초과·수량이 아닌 숫자(전화번호 등) 규칙은 v1 과 같다
 * - 애매하면 REVIEW (판매자가 정함). 이유와 추정한 상품·수량을 같이 준다
 * </pre>
 */
public final class CommentParser {

    private static final Pattern CANCEL = Pattern.compile("취소|캔슬");
    private static final Pattern CANCEL_WORDS = Pattern.compile("취소|캔슬");
    private static final Pattern MODIFY = Pattern.compile("수정|변경|바꿔|말고");
    private static final int MAX_QUANTITY = 30;

    /** 문구 하나 → 그 문구를 가진 상품들 (같은 문구를 여러 상품에 둘 수 있다) */
    private record Phrase(String compact, List<CatalogProduct> products) {
    }

    /** 원문에서 찾은 문구 자리 */
    private record Match(int start, int end, Phrase phrase) {
    }

    /** 문구 오른쪽 구간 하나를 읽은 결과: 확정(item) 또는 확인 필요(reason + 추정 estimate) */
    private record Segment(CommentItem item, String reason, CommentItem estimate) {

        static Segment ok(CatalogProduct p, int quantity) {
            return new Segment(new CommentItem(p.id(), quantity), null, null);
        }

        static Segment review(String reason, CatalogProduct p, Integer quantity) {
            return new Segment(null, reason, p == null || quantity == null ? null : new CommentItem(p.id(), quantity));
        }
    }

    private final List<CatalogProduct> products;
    private final List<Phrase> phrases;

    private CommentParser(List<CatalogProduct> products, boolean numberKeywords) {
        this.products = List.copyOf(products);
        Map<String, List<CatalogProduct>> byPhrase = new LinkedHashMap<>();
        for (CatalogProduct p : products) {
            Set<String> own = new LinkedHashSet<>();
            p.keywords().forEach(k -> own.add(compact(k)));
            if (numberKeywords) {
                own.add(p.no() + "번");
            }
            own.stream().filter(k -> !k.isEmpty())
                    .forEach(k -> byPhrase.computeIfAbsent(k, x -> new ArrayList<>()).add(p));
        }
        this.phrases = byPhrase.entrySet().stream().map(e -> new Phrase(e.getKey(), List.copyOf(e.getValue())))
                .sorted(Comparator.comparingInt((Phrase ph) -> ph.compact().length()).reversed())
                .toList();
    }

    public static CommentParser of(List<CatalogProduct> products, boolean numberKeywords) {
        return new CommentParser(products, numberKeywords);
    }

    /** 같은 문구가 두 상품 이상에 있는 것: 문구 → 상품 번호들 (공구 화면 안내용) */
    public static Map<String, List<Integer>> sharedKeywords(List<CatalogProduct> products) {
        Map<String, String> shown = new LinkedHashMap<>();
        Map<String, List<Integer>> numbers = new LinkedHashMap<>();
        for (CatalogProduct p : products) {
            for (String k : new LinkedHashSet<>(p.keywords())) {
                String key = compact(k);
                if (key.isEmpty()) {
                    continue;
                }
                shown.putIfAbsent(key, k.trim());
                List<Integer> nos = numbers.computeIfAbsent(key, x -> new ArrayList<>());
                if (!nos.contains(p.no())) {
                    nos.add(p.no());
                }
            }
        }
        Map<String, List<Integer>> shared = new LinkedHashMap<>();
        numbers.forEach((key, nos) -> {
            if (nos.size() > 1) {
                shared.put(shown.get(key), nos);
            }
        });
        return shared;
    }

    /** 비교용: 띄어쓰기를 빼고 영문은 소문자로 */
    static String compact(String text) {
        return text == null ? "" : text.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    public CommentParse parse(String content) {
        String text = BandText.plain(content);
        if (text.isBlank() || products.isEmpty()) {
            return CommentParse.notOrder(clean(text));
        }
        List<Match> matches = findMatches(text);
        boolean cancel = CANCEL.matcher(text).find();
        if (matches.isEmpty()) {
            return products.size() == 1 ? singleWithoutKeyword(text, products.get(0)) : withoutKeyword(text, cancel);
        }
        String memo = memo(text, matches);
        if (cancel) {
            return cancelWithKeywords(text, matches, memo);
        }
        List<Segment> segments = new ArrayList<>();
        for (int i = 0; i < matches.size(); i++) {
            Match m = matches.get(i);
            int end = i + 1 < matches.size() ? matches.get(i + 1).start() : text.length();
            segments.add(resolve(m.phrase().products(), text.substring(m.end(), end)));
        }
        List<CommentItem> items = merge(segments.stream().map(Segment::item).filter(java.util.Objects::nonNull).toList());
        List<CommentItem> estimate = merge(segments.stream()
                .map(s -> s.item() != null ? s.item() : s.estimate()).filter(java.util.Objects::nonNull).toList());
        String reason = segments.stream().map(Segment::reason).filter(java.util.Objects::nonNull).findFirst().orElse(null);
        if (reason != null) {
            return CommentParse.review(estimate, memo, reason);
        }
        if (MODIFY.matcher(text).find()) {
            return CommentParse.review(items, memo, "수정·변경 요청");
        }
        if (items.stream().anyMatch(i -> i.quantity() <= 0 || i.quantity() > MAX_QUANTITY)) {
            return CommentParse.review(items, memo, "수량이 0 이거나 30 초과");
        }
        return CommentParse.order(items, memo);
    }

    // ---------- 상품 문구가 없는 댓글 ----------

    /** 상품 1개 공구: v1 규칙 + 용량 */
    private CommentParse singleWithoutKeyword(String text, CatalogProduct p) {
        List<ProductSize> sizes = ProductSize.findAll(text);
        ParseResult r = CommentOrderParser.parse(blank(text, sizes));
        String memo = r.memo();
        if (r.type() == ParseType.CANCEL && sizes.isEmpty()) {
            return CommentParse.cancel(Set.of(), memo);
        }
        if (CANCEL.matcher(text).find()) {
            return CommentParse.review(List.of(), memo, "취소와 수량이 함께 있음");
        }
        if (sizes.isEmpty()) {
            return switch (r.type()) {
                case ORDER -> CommentParse.order(List.of(new CommentItem(p.id(), r.quantity())), memo);
                case REVIEW -> CommentParse.review(r.quantity() == null ? List.of() : List.of(new CommentItem(p.id(), r.quantity())),
                        memo, r.reviewReason());
                default -> CommentParse.notOrder(memo);
            };
        }
        Segment s = resolve(List.of(p), text);
        if (s.item() == null) {
            return CommentParse.review(s.estimate() == null ? List.of() : List.of(s.estimate()), memo, s.reason());
        }
        if (MODIFY.matcher(text).find()) {
            return CommentParse.review(List.of(s.item()), memo, "수정·변경 요청");
        }
        if (s.item().quantity() <= 0 || s.item().quantity() > MAX_QUANTITY) {
            return CommentParse.review(List.of(s.item()), memo, "수량이 0 이거나 30 초과");
        }
        return CommentParse.order(List.of(s.item()), memo);
    }

    /** 상품 2개 이상인데 문구가 없음: 수량이 있으면 어느 상품인지 몰라 확인 필요, 없으면 잡담 */
    private CommentParse withoutKeyword(String text, boolean cancel) {
        List<ProductSize> sizes = ProductSize.findAll(text);
        ParseResult r = CommentOrderParser.parse(blank(text, sizes));
        if (cancel) {
            return r.type() == ParseType.CANCEL && sizes.isEmpty() ? CommentParse.cancel(Set.of(), r.memo())
                    : CommentParse.review(List.of(), r.memo(), "취소와 수량이 함께 있음");
        }
        if (r.type() == ParseType.NOT_ORDER && sizes.isEmpty()) {
            return CommentParse.notOrder(r.memo());
        }
        return CommentParse.review(List.of(), r.memo(), "상품 문구를 찾지 못함");
    }

    // ---------- 문구가 있는 댓글 ----------

    private CommentParse cancelWithKeywords(String text, List<Match> matches, String memo) {
        String withoutCancel = CANCEL_WORDS.matcher(text).replaceAll(m -> " ".repeat(m.group().length()));
        for (int i = 0; i < matches.size(); i++) {
            int end = i + 1 < matches.size() ? matches.get(i + 1).start() : text.length();
            if (hasQuantity(withoutCancel.substring(matches.get(i).end(), end))) {
                return CommentParse.review(List.of(), memo, "취소와 수량이 함께 있음");
            }
        }
        Set<Long> cancelled = new LinkedHashSet<>();
        for (Match m : matches) {
            if (m.phrase().products().size() > 1) {
                return CommentParse.review(List.of(), memo, "어느 상품을 취소하는지 모름 (" + nos(m.phrase().products()) + ")");
            }
            cancelled.add(m.phrase().products().get(0).id());
        }
        return CommentParse.cancel(cancelled, memo);
    }

    /** 문구 오른쪽 구간(상품 1개 공구에서 문구 없이 용량을 적었으면 댓글 전체)에서 수량을 읽어 상품을 정한다 */
    private Segment resolve(List<CatalogProduct> candidates, String segment) {
        List<ProductSize> sizes = ProductSize.findAll(segment);
        ParseResult r = CommentOrderParser.parse(blank(segment, sizes));
        Integer count = r.type() == ParseType.ORDER ? r.quantity() : null;
        boolean countUnclear = r.type() == ParseType.REVIEW;
        if (sizes.size() > 1) {
            return Segment.review("용량이 여러 개", null, null);
        }
        if (sizes.size() == 1) {
            ProductSize size = sizes.get(0);
            List<CatalogProduct> exact = candidates.stream().filter(p -> size.sameAs(p.size())).toList();
            if (exact.size() == 1) {
                CatalogProduct p = exact.get(0);
                if (countUnclear) {
                    return Segment.review(r.reviewReason(), p, r.quantity() == null ? 1 : r.quantity());
                }
                return Segment.ok(p, count == null ? 1 : count);
            }
            if (exact.size() > 1) {
                return Segment.review("같은 용량 상품이 여러 개 (" + nos(exact) + ")", null, null);
            }
            List<CatalogProduct> multiples = candidates.stream()
                    .filter(p -> p.size() != null && size.multipleOf(p.size()) != null && size.multipleOf(p.size()) > 0)
                    .toList();
            if (multiples.size() == 1) {
                CatalogProduct p = multiples.get(0);
                int units = size.multipleOf(p.size());
                if (count != null || countUnclear) {
                    int times = count != null ? count : r.quantity() == null ? 1 : r.quantity();
                    return Segment.review("용량과 개수가 같이 있음", p, units * times);
                }
                return Segment.ok(p, units);
            }
            if (multiples.size() > 1) {
                return Segment.review("용량으로 상품을 가를 수 없음 (" + nos(multiples) + ")", null, null);
            }
            // 용량이 없는 상품 하나에 "2kg"처럼 적은 경우: v1 처럼 수량으로 본다 (단위로 kg 를 쓰는 상품)
            if (candidates.size() == 1 && candidates.get(0).size() == null && count == null && !countUnclear
                    && size.plainNumber() != null) {
                return Segment.ok(candidates.get(0), size.plainNumber());
            }
            return Segment.review("용량이 맞는 상품이 없음 (" + size.text().trim() + ")", null, null);
        }
        if (candidates.size() > 1) {
            return Segment.review(nos(candidates) + " 중 어느 상품인지 모름", null, null);
        }
        CatalogProduct p = candidates.get(0);
        if (countUnclear) {
            return Segment.review(r.reviewReason(), p, r.quantity());
        }
        if (count == null) {
            return Segment.review("수량이 없음", p, 1);
        }
        return Segment.ok(p, count);
    }

    private static boolean hasQuantity(String segment) {
        if (!ProductSize.findAll(segment).isEmpty()) {
            return true;
        }
        ParseType type = CommentOrderParser.parse(segment).type();
        return type == ParseType.ORDER || type == ParseType.REVIEW;
    }

    // ---------- 문구 찾기 ----------

    private List<Match> findMatches(String text) {
        StringBuilder compact = new StringBuilder();
        List<Integer> origin = new ArrayList<>();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!Character.isWhitespace(c)) {
                compact.append(Character.toLowerCase(c));
                origin.add(i);
            }
        }
        String s = compact.toString();
        boolean[] used = new boolean[s.length()];
        List<int[]> found = new ArrayList<>();
        List<Phrase> foundPhrase = new ArrayList<>();
        for (Phrase phrase : phrases) {
            String k = phrase.compact();
            int from = 0;
            while (from <= s.length() - k.length()) {
                int at = s.indexOf(k, from);
                if (at < 0) {
                    break;
                }
                int end = at + k.length();
                if (fitsBoundary(s, at, end, k) && free(used, at, end)) {
                    for (int i = at; i < end; i++) {
                        used[i] = true;
                    }
                    found.add(new int[] {at, end});
                    foundPhrase.add(phrase);
                }
                from = at + 1;
            }
        }
        List<Match> matches = new ArrayList<>();
        for (int i = 0; i < found.size(); i++) {
            int[] f = found.get(i);
            matches.add(new Match(origin.get(f[0]), origin.get(f[1] - 1) + 1, foundPhrase.get(i)));
        }
        matches.sort(Comparator.comparingInt(Match::start));
        return matches;
    }

    private static boolean fitsBoundary(String s, int start, int end, String keyword) {
        if (Character.isDigit(keyword.charAt(0)) && start > 0 && Character.isDigit(s.charAt(start - 1))) {
            return false;
        }
        if (Character.isDigit(keyword.charAt(keyword.length() - 1)) && end < s.length() && Character.isDigit(s.charAt(end))) {
            return false;
        }
        // "2번째"는 상품 번호가 아니다
        return !(keyword.endsWith("번") && end < s.length() && s.charAt(end) == '째');
    }

    private static boolean free(boolean[] used, int start, int end) {
        for (int i = start; i < end; i++) {
            if (used[i]) {
                return false;
            }
        }
        return true;
    }

    // ---------- 도우미 ----------

    /** 용량 자리를 같은 길이의 공백으로 가린다 (v1 수량 규칙이 "1.5kg"를 1과 5로 읽지 않게) */
    private static String blank(String text, List<ProductSize> sizes) {
        StringBuilder sb = new StringBuilder(text);
        for (ProductSize size : sizes) {
            for (int i = size.start(); i < size.end(); i++) {
                sb.setCharAt(i, ' ');
            }
        }
        return sb.toString();
    }

    /** 메모: 문구 앞 말 + 각 구간에서 수량을 뺀 말 (v1 메모 규칙) */
    private static String memo(String text, List<Match> matches) {
        List<String> parts = new ArrayList<>();
        parts.add(text.substring(0, matches.get(0).start()));
        for (int i = 0; i < matches.size(); i++) {
            int end = i + 1 < matches.size() ? matches.get(i + 1).start() : text.length();
            parts.add(text.substring(matches.get(i).end(), end));
        }
        return clean(parts.stream().map(p -> {
            List<ProductSize> sizes = ProductSize.findAll(p);
            return CommentOrderParser.parse(blank(p, sizes)).memo();
        }).collect(Collectors.joining(" ")));
    }

    private static String clean(String text) {
        return text == null ? "" : text.replaceAll("\\s+", " ").trim();
    }

    private static List<CommentItem> merge(List<CommentItem> items) {
        Map<Long, Integer> sum = new LinkedHashMap<>();
        items.forEach(i -> sum.merge(i.productId(), i.quantity(), Integer::sum));
        return sum.entrySet().stream().map(e -> new CommentItem(e.getKey(), e.getValue())).toList();
    }

    private static String nos(List<CatalogProduct> products) {
        return products.stream().map(p -> p.no() + "번").collect(Collectors.joining("·"));
    }
}
