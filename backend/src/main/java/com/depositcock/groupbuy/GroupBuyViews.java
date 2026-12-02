package com.depositcock.groupbuy;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.depositcock.commentorder.BandCommentRepository;
import com.depositcock.commentorder.CatalogProduct;
import com.depositcock.commentorder.CommentOrders;
import com.depositcock.commentorder.CommentParser;
import com.depositcock.commentorder.OrderAggregator.CustomerTotal;
import com.depositcock.commentorder.ProductSize;
import com.depositcock.common.Notice;
import com.depositcock.groupbuy.GroupBuyDtos.Dashboard;
import com.depositcock.groupbuy.GroupBuyDtos.GroupBuyDetail;
import com.depositcock.groupbuy.GroupBuyDtos.GroupBuyResponse;
import com.depositcock.groupbuy.GroupBuyDtos.GroupBuySummary;
import com.depositcock.groupbuy.GroupBuyDtos.ProductResponse;
import com.depositcock.order.CustomerOrder;
import com.depositcock.order.CustomerOrderRepository;
import com.depositcock.order.OrderDtos.SellerOrder;
import com.depositcock.order.OrderMapper;
import com.depositcock.reply.ReplyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 공구 목록·상세 화면 (공구 + 요약 + 주문 목록 + 댓글 합계 비교) */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class GroupBuyViews {

    private final GroupBuyRepository groupBuyRepository;
    private final GroupBuyService groupBuyService;
    private final CustomerOrderRepository orderRepository;
    private final BandCommentRepository commentRepository;
    private final CommentOrders commentOrders;
    private final ReplyService replyService;
    private final Clock clock;

    public List<GroupBuySummary> list() {
        Map<Long, Long> pending = replyService.pendingCounts();
        return groupBuyRepository.findAllByOrderByIdDesc().stream().map(g -> {
            Snapshot s = snapshot(g);
            return GroupBuySummary.builder()
                    .id(g.getId())
                    .title(g.getTitle())
                    .bandName(g.getBandName())
                    .status(g.getStatus())
                    .statusLabel(g.getStatus().getLabel())
                    .closeAt(g.getCloseAt())
                    .createdAt(g.getCreatedAt())
                    .lastSyncedAt(g.getLastSyncedAt())
                    .lastSyncTriedAt(g.getLastSyncTriedAt())
                    .syncError(g.getSyncError())
                    .dashboard(dashboard(s, pending.getOrDefault(g.getId(), 0L)))
                    .build();
        }).toList();
    }

    public GroupBuyResponse response(Long id) {
        GroupBuy g = groupBuyService.get(id);
        return response(g, orderRepository.findByGroupBuyIdOrderByOrderNoAsc(g.getId()));
    }

    public GroupBuyDetail detail(Long id) {
        GroupBuy g = groupBuyService.get(id);
        Snapshot s = snapshot(g);
        return new GroupBuyDetail(response(g, s.orders()), dashboard(s, replyService.pendingCount(g.getId())), s.sellerOrders());
    }

    /** 한 공구의 주문 + 댓글 합계를 한 번 읽어 화면 값으로 만든다 */
    private record Snapshot(List<CustomerOrder> orders, List<SellerOrder> sellerOrders, int reviewCount, int commentCount) {
    }

    private Snapshot snapshot(GroupBuy g) {
        List<CustomerOrder> orders = orderRepository.findByGroupBuyIdOrderByOrderNoAsc(g.getId());
        var comments = commentRepository.findByGroupBuyIdOrderByCommentedAtAscIdAsc(g.getId());
        CommentOrders.Analysis analysis = commentOrders.analyze(g, comments);
        Map<Long, Product> products = new HashMap<>();
        g.getProducts().forEach(p -> products.put(p.getId(), p));
        List<SellerOrder> sellerOrders = orders.stream().map(o -> {
            CustomerTotal total = analysis.totals().get(o.getCustomer().getIdentityKey());
            return OrderMapper.toSellerOrder(o, total, products);
        }).toList();
        return new Snapshot(orders, sellerOrders, analysis.pendingReviewCount(), comments.size());
    }

    private static Dashboard dashboard(Snapshot s, long pendingReplies) {
        int orderCount = 0;
        int quantity = 0;
        long amount = 0;
        int paid = 0;
        int unpaid = 0;
        int pickedUp = 0;
        int refund = 0;
        int cancelled = 0;
        int mismatch = 0;
        for (SellerOrder o : s.sellerOrders()) {
            if (o.commentDiffers()) {
                mismatch++;
            }
            if (!o.active()) {
                cancelled++;
                if (o.refundRequired() && o.refundedAt() == null) {
                    refund++;
                }
                continue;
            }
            orderCount++;
            quantity += o.totalQuantity();
            amount += o.expectedAmount();
            if (o.paid()) {
                paid++;
            } else {
                unpaid++;
            }
            if (o.pickedUp()) {
                pickedUp++;
            }
        }
        return Dashboard.builder()
                .orderCount(orderCount)
                .totalQuantity(quantity)
                .totalAmount(amount)
                .paidCount(paid)
                .unpaidCount(unpaid)
                .pickedUpCount(pickedUp)
                .refundPendingCount(refund)
                .cancelledCount(cancelled)
                .reviewCount(s.reviewCount())
                .mismatchCount(mismatch)
                .pendingReplyCount(pendingReplies)
                .commentCount(s.commentCount())
                .build();
    }

    GroupBuyResponse response(GroupBuy g, List<CustomerOrder> orders) {
        Map<Long, Integer> ordered = new HashMap<>();
        orders.stream().filter(CustomerOrder::isActive)
                .forEach(o -> o.quantities().forEach((id, q) -> ordered.merge(id, q, Integer::sum)));
        List<Product> products = g.sortedProducts();
        List<CatalogProduct> catalog = products.stream()
                .map(p -> new CatalogProduct(p.getId(), p.getSortOrder(), p.getName(), ProductSize.parse(p.getSizeText()),
                        p.keywordList()))
                .toList();
        List<String> notices = CommentParser.sharedKeywords(catalog).entrySet().stream()
                .map(e -> Notice.KEYWORD_SHARED.text(e.getKey(),
                        e.getValue().stream().map(n -> n + "번").collect(Collectors.joining("·"))))
                .toList();
        return GroupBuyResponse.builder()
                .id(g.getId())
                .title(g.getTitle())
                .bandKey(g.getBandKey())
                .bandName(g.getBandName())
                .postKey(g.getPostKey())
                .postSummary(g.getPostSummary())
                .postCreatedAt(g.getPostCreatedAt())
                .status(g.getStatus())
                .statusLabel(statusLabel(g))
                .closeAt(g.getCloseAt())
                .numberKeywords(g.isNumberKeywords())
                .bankName(g.getBankName())
                .accountNumber(g.getAccountNumber())
                .accountHolder(g.getAccountHolder())
                .adminNames(g.getAdminNames())
                .sellerName(g.getSellerName())
                .lastSyncedAt(g.getLastSyncedAt())
                .lastSyncTriedAt(g.getLastSyncTriedAt())
                .syncError(g.getSyncError())
                .commentsPurgedAt(g.getCommentsPurgedAt())
                .createdAt(g.getCreatedAt())
                .products(products.stream().map(p -> {
                    int sold = ordered.getOrDefault(p.getId(), 0);
                    return ProductResponse.builder()
                            .id(p.getId())
                            .no(p.getSortOrder())
                            .name(p.getName())
                            .sizeText(p.getSizeText())
                            .sizeRecognized(p.getSizeText() == null || ProductSize.parse(p.getSizeText()) != null)
                            .displayName(p.displayName())
                            .unitPrice(p.getUnitPrice())
                            .stockLimit(p.getStockLimit())
                            .ordered(sold)
                            .remaining(p.getStockLimit() == null ? null : p.getStockLimit() - sold)
                            .keywords(p.keywordList())
                            .build();
                }).toList())
                .keywordNotices(notices)
                .guideText(OrderGuide.text(g))
                .build();
    }

    private String statusLabel(GroupBuy g) {
        if (g.getCommentsPurgedAt() != null) {
            return "마감 · 댓글 원문 지움";
        }
        if (g.isOpen() && g.getCloseAt() != null && !g.getCloseAt().isAfter(LocalDateTime.now(clock))) {
            return "마감 시각 지남";
        }
        return g.getStatus().getLabel();
    }
}
