package com.depositcock.reply;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.depositcock.commentorder.BandComment;
import com.depositcock.commentorder.CommentOrders;
import com.depositcock.groupbuy.GroupBuy;
import com.depositcock.order.CustomerOrder;
import com.depositcock.order.CustomerOrderRepository;
import com.depositcock.order.DepositConfirmation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 주문 상태를 보고 확인 댓글 초안을 만들거나 고친다 (13-5-4, 구매자별 합계).
 * <pre>
 * 주문 확인: 주문이 살아 있으면 지금 주문 내용으로. 아직 안 보낸 초안이 있으면 그 문구를 고치고(판매자가 고친 문구면 건너뛰고 새로),
 *           마지막 주문 확인과 내용이 다르면 새 초안
 * 취소 확인: 주문 확인을 보낸 뒤 주문이 취소되면 하나. 다시 살아나면 안 보낸 취소 초안은 건너뜀
 * 입금 확인: 입금 확정마다 하나. 확정을 취소하면 안 보낸 초안은 건너뜀
 * </pre>
 * 판매자가 꺼 둔 종류는 새로 만들지 않는다. 공구 행을 잠근 트랜잭션 안에서 부른다.
 */
@Component
@RequiredArgsConstructor
public class ReplyDrafts {

    private final ReplyDraftRepository repository;
    private final CustomerOrderRepository orderRepository;
    private final ReplyTemplates templates;

    @Transactional(propagation = Propagation.MANDATORY)
    public void refresh(GroupBuy groupBuy, LocalDateTime now) {
        Map<Long, List<ReplyDraft>> byCustomer = repository.findByGroupBuyIdOrderByIdAsc(groupBuy.getId()).stream()
                .collect(Collectors.groupingBy(d -> d.getCustomer().getId()));
        for (CustomerOrder order : orderRepository.findByGroupBuyIdOrderByOrderNoAsc(groupBuy.getId())) {
            List<ReplyDraft> drafts = new ArrayList<>(byCustomer.getOrDefault(order.getCustomerId(), List.of()));
            refreshOrder(groupBuy, order, drafts, now);
            refreshCancel(groupBuy, order, drafts, now);
            refreshPaid(groupBuy, order, drafts, now);
        }
    }

    private void refreshOrder(GroupBuy groupBuy, CustomerOrder order, List<ReplyDraft> drafts, LocalDateTime now) {
        List<ReplyDraft> mine = of(drafts, ReplyKind.ORDER);
        if (!order.isActive() || order.totalQuantity() == 0) {
            mine.stream().filter(d -> d.getStatus().isPending()).forEach(d -> d.skip(now));
            return;
        }
        String key = orderKey(order);
        Optional<ReplyDraft> pending = mine.stream().filter(d -> d.getStatus().isPending()).reduce((a, b) -> b);
        if (pending.isPresent()) {
            ReplyDraft draft = pending.get();
            if (draft.getContentKey().equals(key)) {
                return;
            }
            if (!draft.isEdited()) {
                draft.regenerate(templates.render(ReplyKind.ORDER, groupBuy, order), key, now);
                return;
            }
            draft.skip(now); // 판매자가 고친 문구는 그대로 두지 않고 지금 내용으로 새로 만든다
        }
        ReplyDraft last = mine.stream().filter(d -> !d.getStatus().isPending()).reduce((a, b) -> b).orElse(null);
        if (last != null && last.getContentKey().equals(key)) {
            return; // 같은 내용으로 이미 보냈거나 건너뜀
        }
        if (templates.enabled(ReplyKind.ORDER)) {
            save(drafts, new ReplyDraft(groupBuy.getId(), order.getCustomer(), ReplyKind.ORDER,
                    templates.render(ReplyKind.ORDER, groupBuy, order), key, now));
        }
    }

    private void refreshCancel(GroupBuy groupBuy, CustomerOrder order, List<ReplyDraft> drafts, LocalDateTime now) {
        List<ReplyDraft> mine = of(drafts, ReplyKind.CANCEL);
        if (order.isActive()) {
            mine.stream().filter(d -> d.getStatus().isPending()).forEach(d -> d.skip(now));
            return;
        }
        // 주문 확인을 보낸 적이 있을 때만 취소 확인을 단다 (보낸 적 없으면 알릴 것이 없다)
        Optional<ReplyDraft> sentOrder = of(drafts, ReplyKind.ORDER).stream()
                .filter(d -> d.getStatus() == ReplyStatus.SENT || d.getStatus() == ReplyStatus.QUEUED)
                .max(Comparator.comparing(ReplyDraft::getId));
        if (sentOrder.isEmpty()) {
            return;
        }
        String key = "cancel:" + sentOrder.get().getId();
        if (mine.stream().anyMatch(d -> d.getContentKey().equals(key)) || !templates.enabled(ReplyKind.CANCEL)) {
            return;
        }
        save(drafts, new ReplyDraft(groupBuy.getId(), order.getCustomer(), ReplyKind.CANCEL,
                templates.render(ReplyKind.CANCEL, groupBuy, order), key, now));
    }

    private void refreshPaid(GroupBuy groupBuy, CustomerOrder order, List<ReplyDraft> drafts, LocalDateTime now) {
        List<ReplyDraft> mine = of(drafts, ReplyKind.PAID);
        String key = order.activeConfirmation().map(DepositConfirmation::getId).map(id -> "paid:" + id).orElse(null);
        mine.stream().filter(d -> d.getStatus().isPending() && !d.getContentKey().equals(key)).forEach(d -> d.skip(now));
        if (key == null || !order.isActive() || mine.stream().anyMatch(d -> d.getContentKey().equals(key))
                || !templates.enabled(ReplyKind.PAID)) {
            return;
        }
        save(drafts, new ReplyDraft(groupBuy.getId(), order.getCustomer(), ReplyKind.PAID,
                templates.render(ReplyKind.PAID, groupBuy, order), key, now));
    }

    /**
     * 보낸 확인 댓글을 가져온 판매자 댓글에서 찾아 댓글 key 를 붙인다 ([밴드에서 지우기]에 씀, 8-9).
     * 댓글 작성 응답에는 comment_key 가 없어서 (8-3) 본문·시각으로 찾는다.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void linkSent(GroupBuy groupBuy, List<BandComment> sellerComments) {
        List<ReplyDraft> unlinked = repository.findByGroupBuyIdOrderByIdAsc(groupBuy.getId()).stream()
                .filter(d -> d.getStatus() == ReplyStatus.SENT && d.getBandCommentKey() == null && d.getRemovedAt() == null)
                .toList();
        if (unlinked.isEmpty()) {
            return;
        }
        Set<String> taken = repository.findByGroupBuyIdOrderByIdAsc(groupBuy.getId()).stream()
                .map(ReplyDraft::getBandCommentKey).filter(java.util.Objects::nonNull).collect(Collectors.toCollection(HashSet::new));
        for (ReplyDraft draft : unlinked) {
            String body = CommentOrders.normalizedText(draft.getBody());
            sellerComments.stream()
                    .filter(c -> !taken.contains(c.getCommentKey()))
                    .filter(c -> CommentOrders.normalizedText(c.getContent()).equals(body))
                    .filter(c -> draft.getSentAt() == null || !c.getCommentedAt().isBefore(draft.getSentAt().minusMinutes(10)))
                    .findFirst()
                    .ifPresent(c -> {
                        draft.linkBandComment(c.getCommentKey());
                        taken.add(c.getCommentKey());
                    });
        }
    }

    /** 주문 확인의 내용 키: 상품별 수량 + 금액 */
    static String orderKey(CustomerOrder order) {
        String items = order.quantities().entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(e -> e.getKey() + "x" + e.getValue()).collect(Collectors.joining(","));
        return "order:" + items + ":" + order.getExpectedAmount();
    }

    private void save(List<ReplyDraft> drafts, ReplyDraft draft) {
        drafts.add(repository.save(draft));
    }

    private static List<ReplyDraft> of(List<ReplyDraft> drafts, ReplyKind kind) {
        return drafts.stream().filter(d -> d.getKind() == kind).toList();
    }
}
