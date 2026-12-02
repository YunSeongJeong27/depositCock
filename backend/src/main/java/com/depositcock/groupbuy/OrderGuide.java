package com.depositcock.groupbuy;

import java.util.List;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * 밴드 공구 글에 붙일 주문 방법 안내 문구 (2026-12-02 Q2 사용자 요청 "번호와 수량 등을 적어야 바로 주문접수됩니다 라는 식의 간단문구").
 * 판매자가 공구 화면에서 [복사]해 밴드 글에 붙인다 (13-5-1).
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class OrderGuide {

    public static String text(GroupBuy groupBuy) {
        List<Product> products = groupBuy.sortedProducts();
        StringBuilder sb = new StringBuilder("📌 주문 방법\n");
        if (products.size() <= 1) {
            sb.append("댓글에 수량을 적어 주세요. 바로 주문 접수됩니다.\n");
            sb.append("예) 2개\n");
        } else if (groupBuy.isNumberKeywords()) {
            sb.append("댓글에 상품 번호와 수량을 적어 주세요. 바로 주문 접수됩니다.\n");
            sb.append("예) ").append(products.get(0).getSortOrder()).append("번 2개 / ")
                    .append(products.get(1).getSortOrder()).append("번 1개\n");
        } else {
            sb.append("댓글에 상품 이름과 수량을 적어 주세요. 바로 주문 접수됩니다.\n");
            sb.append("예) ").append(products.get(0).getName()).append(" 2개 / ")
                    .append(products.get(1).getName()).append(" 1개\n");
        }
        for (Product p : products) {
            if (products.size() > 1 && groupBuy.isNumberKeywords()) {
                sb.append(p.getSortOrder()).append("번 ");
            }
            sb.append(p.displayName()).append(' ').append(String.format("%,d원", p.getUnitPrice())).append('\n');
        }
        return sb.toString().trim();
    }
}
