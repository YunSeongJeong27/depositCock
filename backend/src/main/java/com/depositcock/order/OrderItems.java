package com.depositcock.order;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.depositcock.common.ApiException;
import com.depositcock.common.ErrorCode;
import com.depositcock.groupbuy.Product;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * 주문 상품·금액 바꾸기 공통 처리 (댓글 자동 반영과 판매자 주문 변경이 같이 씀).
 * - 원래 있던 상품은 주문 당시 단가 그대로, 새로 들어온 상품은 지금 단가
 * - 금액이 바뀌면 "금액이 정해진 시각"을 amountAt 으로 (입금 대조 1시간 규칙 기준)
 * - 바뀐 내용을 사람이 읽는 문장으로 돌려준다 ("양념게장 1.5KG 1→2개", "금액 35,000원→70,000원")
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class OrderItems {

    /**
     * @param wanted   상품 id → 수량 (0 이하는 뺌)
     * @param products 공구의 상품 (id → 상품)
     * @return 바뀐 내용 (안 바뀌었으면 빈 목록)
     */
    public static List<String> apply(CustomerOrder order, Map<Long, Integer> wanted, Map<Long, Product> products,
                                     LocalDateTime amountAt, LocalDateTime now) {
        List<String> changes = new ArrayList<>();
        Map<Long, OrderItem> current = new LinkedHashMap<>();
        order.getItems().forEach(i -> current.put(i.getProduct().getId(), i));
        Set<Long> ids = new LinkedHashSet<>(current.keySet());
        ids.addAll(wanted.keySet());
        for (Long productId : ids) {
            OrderItem item = current.get(productId);
            int before = item == null ? 0 : item.getQuantity();
            int after = Math.max(0, wanted.getOrDefault(productId, 0));
            if (before == after) {
                continue;
            }
            Product product = products.get(productId);
            if (item == null && product == null) {
                throw new ApiException(ErrorCode.PRODUCT_NOT_FOUND);
            }
            String name = item == null ? product.displayName() : item.getProductNameSnapshot();
            changes.add(name + " " + before + "→" + after + "개");
            if (item == null) {
                order.addItem(new OrderItem(order, product, after));
            } else if (after == 0) {
                order.removeItem(item);
            } else {
                item.setQuantity(after);
            }
        }
        long amount = order.getItems().stream().mapToLong(i -> (long) i.getUnitPriceSnapshot() * i.getQuantity()).sum();
        if (amount > CustomerOrder.MAX_AMOUNT) {
            throw new ApiException(ErrorCode.ORDER_AMOUNT_TOO_LARGE);
        }
        int beforeAmount = order.getExpectedAmount();
        order.fillAmount((int) amount);
        if (beforeAmount != amount) {
            if (!order.getItems().isEmpty() || beforeAmount != 0) {
                changes.add("금액 " + won(beforeAmount) + "→" + won(amount));
            }
            order.markAmountSet(amountAt);
        }
        if (!changes.isEmpty()) {
            order.touch(now);
        }
        return changes;
    }

    public static String won(long amount) {
        return String.format("%,d원", amount);
    }
}
