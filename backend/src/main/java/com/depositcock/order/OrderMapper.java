package com.depositcock.order;

import java.util.List;
import java.util.Map;

import com.depositcock.commentorder.CommentOrders;
import com.depositcock.commentorder.OrderAggregator.CustomerTotal;
import com.depositcock.groupbuy.Product;
import com.depositcock.order.OrderDtos.ChangeRecord;
import com.depositcock.order.OrderDtos.ItemView;
import com.depositcock.order.OrderDtos.PaymentRecord;
import com.depositcock.order.OrderDtos.SellerOrder;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class OrderMapper {

    /**
     * @param total    이 구매자의 댓글 합계 (없으면 null)
     * @param products 상품 id → 상품 (댓글 합계 표시용)
     */
    public static SellerOrder toSellerOrder(CustomerOrder o, CustomerTotal total, Map<Long, Product> products) {
        DisplayStatus status = o.displayStatus();
        List<ItemView> commentItems = total == null ? List.of() : total.items().entrySet().stream()
                .filter(e -> products.containsKey(e.getKey()))
                .map(e -> new ItemView(e.getKey(), products.get(e.getKey()).displayName(), e.getValue(),
                        products.get(e.getKey()).getUnitPrice()))
                .toList();
        return SellerOrder.builder()
                .id(o.getId())
                .orderNo(o.getOrderNo())
                .customerId(o.getCustomerId())
                .bandName(o.getCustomer().getNickname())
                .nickname(o.getNickname())
                .unitAddress(o.getUnitAddress())
                .depositorName(o.getDepositorName())
                .memo(o.getMemo())
                .items(o.getItems().stream().map(i -> new ItemView(i.getProduct().getId(), i.getProductNameSnapshot(),
                        i.getQuantity(), i.getUnitPriceSnapshot())).toList())
                .totalQuantity(o.totalQuantity())
                .expectedAmount(o.getExpectedAmount())
                .status(status)
                .statusLabel(status.getLabel())
                .active(o.isActive())
                .finished(o.isFinished())
                .manual(o.isManual())
                .autoUpdatable(o.isAutoUpdatable())
                .paid(o.isPaid())
                .paidAt(o.getPaidAt())
                .paidDepositorName(o.getPaidDepositorName())
                .paidAmount(o.getPaidAmount())
                .pickedUp(o.isPickedUp())
                .pickedUpAt(o.getPickedUpAt())
                .refundRequired(o.isRefundRequired())
                .refundedAt(o.getRefundedAt())
                .orderedAt(o.getOrderedAt())
                .amountSetAt(o.getAmountSetAt())
                .updatedAt(o.getUpdatedAt())
                .cancelledAt(o.getCancelledAt())
                .cancelledBy(o.getCancelledBy())
                .payments(o.getConfirmations().stream().map(c -> new PaymentRecord(c.getDepositorName(), c.getAmount(),
                        c.isManual(), c.getConfirmedAt(), c.getCancelledAt())).toList())
                .changes(o.getChanges().stream()
                        .map(c -> new ChangeRecord(c.getSummary(), c.getChangedBy(), c.getChangedAt())).toList())
                .commentItems(commentItems)
                .commentDiffers(!o.isAutoUpdatable() && CommentOrders.differs(o, total))
                .reviewCount(total == null ? 0 : total.reviewCount())
                .build();
    }
}
