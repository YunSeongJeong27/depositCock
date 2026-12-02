package com.depositcock.commentorder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 상품 용량·댓글의 용량 (13-5-2). 무게는 g, 부피는 ml 로 바꿔 비교한다 ("1.5KG" = 1500g, "1키로" = 1000g, "1L" = 1000ml).
 *
 * @param amount 기본 단위(g·ml) 값
 * @param kind   WEIGHT(무게) / VOLUME(부피)
 * @param start·end 글자 위치 (댓글에서 찾았을 때)
 */
public record ProductSize(BigDecimal amount, Kind kind, int start, int end, String text) {

    public enum Kind { WEIGHT, VOLUME }

    /** 숫자 + 단위. 단위 뒤에 영문이 바로 이어지면 단위로 보지 않는다 ("1game" 같은 말) */
    private static final Pattern SIZE = Pattern.compile(
            "(?<![\\d.])(\\d+(?:\\.\\d+)?)\\s*(킬로그램|킬로|키로|kg|㎏|그램|g|리터|ml|㎖|l|ℓ)(?![a-zA-Z])",
            Pattern.CASE_INSENSITIVE);

    public static List<ProductSize> findAll(String text) {
        List<ProductSize> sizes = new ArrayList<>();
        if (text == null) {
            return sizes;
        }
        Matcher m = SIZE.matcher(text);
        while (m.find()) {
            BigDecimal number = new BigDecimal(m.group(1));
            String unit = m.group(2).toLowerCase(Locale.ROOT);
            sizes.add(switch (unit) {
                case "킬로그램", "킬로", "키로", "kg", "㎏" -> new ProductSize(number.multiply(BigDecimal.valueOf(1000)),
                        Kind.WEIGHT, m.start(), m.end(), m.group());
                case "그램", "g" -> new ProductSize(number, Kind.WEIGHT, m.start(), m.end(), m.group());
                case "리터", "l", "ℓ" -> new ProductSize(number.multiply(BigDecimal.valueOf(1000)), Kind.VOLUME,
                        m.start(), m.end(), m.group());
                default -> new ProductSize(number, Kind.VOLUME, m.start(), m.end(), m.group());
            });
        }
        return sizes;
    }

    /** 상품 용량 칸 값 하나를 읽는다. 용량이 아니면 null */
    public static ProductSize parse(String sizeText) {
        if (sizeText == null || sizeText.isBlank()) {
            return null;
        }
        List<ProductSize> found = findAll(sizeText.trim());
        if (found.size() != 1) {
            return null;
        }
        ProductSize size = found.get(0);
        // 칸 전체가 용량이어야 한다 ("1.5KG" O, "1.5KG 2팩" X)
        String rest = (sizeText.trim().substring(0, size.start()) + sizeText.trim().substring(size.end())).trim();
        return rest.isEmpty() && size.amount().signum() > 0 ? size : null;
    }

    public boolean sameAs(ProductSize other) {
        return other != null && kind == other.kind && amount.compareTo(other.amount) == 0;
    }

    /** 이 용량이 other 의 몇 배인지 (정수 배가 아니면 null) */
    public Integer multipleOf(ProductSize other) {
        if (other == null || kind != other.kind || other.amount.signum() <= 0) {
            return null;
        }
        BigDecimal[] division = amount.divideAndRemainder(other.amount);
        if (division[1].signum() != 0) {
            return null;
        }
        return division[0].intValueExact();
    }

    /** 단위 없이 쓴 정수 값 (용량이 없는 상품에 "2kg"처럼 적은 경우 v1 처럼 수량으로 본다) */
    public Integer plainNumber() {
        BigDecimal number = new BigDecimal(text.replaceAll("[^0-9.]", ""));
        return number.stripTrailingZeros().scale() <= 0 ? number.intValueExact() : null;
    }
}
