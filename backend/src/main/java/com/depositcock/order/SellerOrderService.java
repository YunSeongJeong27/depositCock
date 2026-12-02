package com.depositcock.order;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.depositcock.commentorder.BandCommentRepository;
import com.depositcock.commentorder.CommentOrders;
import com.depositcock.commentorder.OrderAggregator.CustomerTotal;
import com.depositcock.common.ApiException;
import com.depositcock.common.ErrorCode;
import com.depositcock.common.Texts;
import com.depositcock.groupbuy.GroupBuy;
import com.depositcock.groupbuy.GroupBuyService;
import com.depositcock.groupbuy.Product;
import com.depositcock.order.OrderDtos.EditRequest;
import com.depositcock.order.OrderDtos.ItemRequest;
import com.depositcock.reply.ReplyDrafts;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 판매자 주문 관리: 수령 체크, 직접 고치기, 댓글대로 맞추기, 취소, 환불 완료 (13-5-3).
 * 바꾼 뒤 확인 댓글 초안도 다시 맞춘다.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class SellerOrderService {

    private final GroupBuyService groupBuyService;
    private final CustomerOrderRepository orderRepository;
    private final BandCommentRepository commentRepository;
    private final CommentOrders commentOrders;
    private final ReplyDrafts replyDrafts;
    private final Clock clock;

    private record Locked(GroupBuy groupBuy, CustomerOrder order) {
    }

    private Locked lock(Long groupBuyId, Long orderId) {
        GroupBuy g = groupBuyService.lock(groupBuyId);
        CustomerOrder order = orderRepository.findByIdAndGroupBuyId(orderId, g.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.ORDER_NOT_FOUND));
        return new Locked(g, order);
    }

    public void setPickedUp(Long groupBuyId, Long orderId, boolean pickedUp) {
        Locked l = lock(groupBuyId, orderId);
        if (!l.order().isActive()) {
            throw new ApiException(ErrorCode.ORDER_CANCELLED);
        }
        l.order().markPickedUp(pickedUp, LocalDateTime.now(clock));
    }

    /** 판매자가 직접 고침: 이후 댓글이 바뀌어도 자동으로 따라가지 않는다 ([댓글대로 맞추기]로 되돌림) */
    public void edit(Long groupBuyId, Long orderId, EditRequest r) {
        Locked l = lock(groupBuyId, orderId);
        CustomerOrder order = l.order();
        if (!order.isActive()) {
            throw new ApiException(ErrorCode.CANCELLED_CANNOT_EDIT);
        }
        if (order.isPickedUp()) {
            throw new ApiException(ErrorCode.PICKED_UP_CANNOT_EDIT);
        }
        if (order.isPaid()) {
            throw new ApiException(ErrorCode.PAID_CANNOT_EDIT);
        }
        Map<Long, Integer> wanted = new LinkedHashMap<>();
        for (ItemRequest item : r.items()) {
            if (item.quantity() > 0) {
                wanted.merge(item.productId(), item.quantity(), Integer::sum);
            }
        }
        if (wanted.isEmpty()) {
            throw new ApiException(ErrorCode.QUANTITY_REQUIRED_FOR_CHANGE);
        }
        Map<Long, Product> products = products(l.groupBuy());
        if (!products.keySet().containsAll(wanted.keySet())) {
            throw new ApiException(ErrorCode.PRODUCT_NOT_FOUND);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        List<String> changes = new ArrayList<>(OrderItems.apply(order, wanted, products, now, now));
        changes.addAll(textChanges(order, r));
        if (changes.isEmpty()) {
            throw new ApiException(ErrorCode.NO_CHANGE);
        }
        order.setDepositorName(Texts.blankToNull(r.depositorName()));
        order.setNickname(Texts.blankToNull(r.nickname()));
        order.setUnitAddress(Texts.blankToNull(r.unitAddress()));
        order.setMemo(Texts.blankToNull(r.memo()));
        order.setManual(true);
        order.recordChange(String.join(", ", changes), ChangeActor.SELLER, now);
        orderRepository.flush();
        replyDrafts.refresh(l.groupBuy(), now);
    }

    /** [댓글대로 맞추기]: 지금 댓글 합계로 주문을 바꾸고 다시 댓글을 따라가게 한다 */
    public void followComments(Long groupBuyId, Long orderId) {
        Locked l = lock(groupBuyId, orderId);
        CustomerOrder order = l.order();
        if (order.isPaid()) {
            throw new ApiException(ErrorCode.PAID_CANNOT_EDIT);
        }
        if (order.isPickedUp()) {
            throw new ApiException(ErrorCode.PICKED_UP_CANNOT_EDIT);
        }
        if (order.getRefundedAt() != null) {
            throw new ApiException(ErrorCode.REFUNDED_CANNOT_EDIT);
        }
        GroupBuy g = l.groupBuy();
        CommentOrders.Analysis analysis = commentOrders.analyze(g, commentRepository.findByGroupBuyIdOrderByCommentedAtAscIdAsc(g.getId()));
        CustomerTotal total = analysis.totals().get(order.getCustomer().getIdentityKey());
        Map<Long, Product> products = products(g);
        Map<Long, Integer> wanted = new LinkedHashMap<>();
        if (total != null) {
            total.items().forEach((id, q) -> {
                if (products.containsKey(id)) {
                    wanted.put(id, q);
                }
            });
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (wanted.isEmpty()) {
            throw new ApiException(ErrorCode.COMMENT_TOTAL_EMPTY);
        }
        boolean revived = !order.isActive();
        if (revived) {
            order.reactivate(now);
        }
        LocalDateTime at = total.lastChangeAt() == null ? now : total.lastChangeAt();
        List<String> changes = OrderItems.apply(order, wanted, products, at, now);
        boolean wasManual = order.isManual();
        order.setManual(false);
        if (!revived && changes.isEmpty() && !wasManual) {
            throw new ApiException(ErrorCode.NO_CHANGE);
        }
        order.recordChange("댓글대로 맞춤" + (changes.isEmpty() ? "" : ": " + String.join(", ", changes)),
                ChangeActor.SELLER, now);
        orderRepository.flush();
        replyDrafts.refresh(g, now);
    }

    public void cancel(Long groupBuyId, Long orderId) {
        Locked l = lock(groupBuyId, orderId);
        CustomerOrder order = l.order();
        if (!order.isActive()) {
            throw new ApiException(ErrorCode.ORDER_ALREADY_CANCELLED);
        }
        if (order.isPickedUp()) {
            throw new ApiException(ErrorCode.PICKED_UP_UNCHECK_FIRST);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        order.cancel(ChangeActor.SELLER, now);
        order.recordChange(order.isRefundRequired() ? "판매자가 취소 (환불 필요)" : "판매자가 취소", ChangeActor.SELLER, now);
        orderRepository.flush();
        replyDrafts.refresh(l.groupBuy(), now);
    }

    public void markRefunded(Long groupBuyId, Long orderId) {
        Locked l = lock(groupBuyId, orderId);
        CustomerOrder order = l.order();
        if (!order.isRefundRequired()) {
            throw new ApiException(ErrorCode.REFUND_NOT_REQUIRED);
        }
        if (order.getRefundedAt() != null) {
            throw new ApiException(ErrorCode.ALREADY_REFUNDED);
        }
        order.markRefunded(LocalDateTime.now(clock));
    }

    private static Map<Long, Product> products(GroupBuy g) {
        Map<Long, Product> products = new HashMap<>();
        g.getProducts().forEach(p -> products.put(p.getId(), p));
        return products;
    }

    private static List<String> textChanges(CustomerOrder order, EditRequest r) {
        List<String> changes = new ArrayList<>();
        addIfChanged(changes, "입금자명", order.getDepositorName(), Texts.blankToNull(r.depositorName()));
        addIfChanged(changes, "닉네임", order.getNickname(), Texts.blankToNull(r.nickname()));
        addIfChanged(changes, "동·호수", order.getUnitAddress(), Texts.blankToNull(r.unitAddress()));
        addIfChanged(changes, "메모", order.getMemo(), Texts.blankToNull(r.memo()));
        return changes;
    }

    private static void addIfChanged(List<String> changes, String label, String before, String after) {
        if (!Objects.equals(before, after)) {
            changes.add(label + " " + (before == null ? "없음" : before) + "→" + (after == null ? "없음" : after));
        }
    }
}
