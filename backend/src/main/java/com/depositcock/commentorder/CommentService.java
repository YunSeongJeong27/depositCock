package com.depositcock.commentorder;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.depositcock.band.BandText;
import com.depositcock.common.ApiException;
import com.depositcock.common.ErrorCode;
import com.depositcock.commentorder.CommentDtos.CommentView;
import com.depositcock.commentorder.CommentDtos.CommentsResponse;
import com.depositcock.commentorder.CommentDtos.ProductOption;
import com.depositcock.commentorder.CommentDtos.ResolveRequest;
import com.depositcock.groupbuy.GroupBuy;
import com.depositcock.groupbuy.GroupBuyService;
import com.depositcock.groupbuy.Product;
import com.depositcock.order.CustomerOrder;
import com.depositcock.order.CustomerOrderRepository;
import com.depositcock.order.OrderDtos.ItemRequest;
import com.depositcock.order.OrderDtos.ItemView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 댓글 화면: 가져온 댓글과 해석 결과, 확인 필요 댓글을 판매자가 정하기 (13-5-2) */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CommentService {

    private final GroupBuyService groupBuyService;
    private final BandCommentRepository commentRepository;
    private final CustomerOrderRepository orderRepository;
    private final CommentOrders commentOrders;
    private final CommentSync commentSync;
    private final Clock clock;

    public CommentsResponse list(Long groupBuyId) {
        GroupBuy g = groupBuyService.get(groupBuyId);
        List<BandComment> comments = commentRepository.findByGroupBuyIdOrderByCommentedAtAscIdAsc(g.getId());
        CommentOrders.Analysis analysis = commentOrders.analyze(g, comments);
        Map<Long, Product> products = new HashMap<>();
        g.getProducts().forEach(p -> products.put(p.getId(), p));
        Map<String, Integer> orderNos = orderRepository.findByGroupBuyIdOrderByOrderNoAsc(g.getId()).stream()
                .collect(Collectors.toMap(o -> o.getCustomer().getIdentityKey(), CustomerOrder::getOrderNo, (a, b) -> a));
        List<CommentView> views = comments.stream().map(c -> {
            CommentParse p = analysis.parses().get(c.getId());
            CommentOrders.Excluded excluded = analysis.excluded().get(c.getId());
            List<ItemView> items = p.items().stream().filter(i -> products.containsKey(i.productId()))
                    .map(i -> new ItemView(i.productId(), products.get(i.productId()).displayName(), i.quantity(),
                            products.get(i.productId()).getUnitPrice()))
                    .toList();
            List<String> cancelProducts = p.cancelProducts().stream().filter(products::containsKey)
                    .map(id -> products.get(id).displayName()).toList();
            return new CommentView(c.getId(), c.getAuthorName(), BandText.plain(c.getContent()), c.getCommentedAt(),
                    excluded == null ? null : excludedLabel(excluded), p.type(), typeLabel(p.type()), items,
                    p.type() == ParseType.CANCEL && p.cancelProducts().isEmpty(), cancelProducts, p.memo(),
                    p.reviewReason(), c.hasResolution(), orderNos.get(c.customerKey()));
        }).toList();
        List<ProductOption> options = g.sortedProducts().stream()
                .map(p -> new ProductOption(p.getId(), p.getSortOrder(), p.displayName(), p.getUnitPrice())).toList();
        return new CommentsResponse(views, analysis.pendingReviewCount(), options, g.getLastSyncedAt(), g.getSyncError(),
                g.getCommentsPurgedAt() != null);
    }

    /** 판매자가 댓글 해석을 정한다. 바로 다시 집계해 주문에 반영한다 */
    @Transactional
    public void resolve(Long groupBuyId, Long commentId, ResolveRequest request) {
        GroupBuy g = groupBuyService.lock(groupBuyId);
        BandComment comment = comment(g, commentId);
        List<CommentItem> items = List.of();
        if (!request.notOrder()) {
            Set<Long> productIds = g.getProducts().stream().map(Product::getId).collect(Collectors.toSet());
            List<ItemRequest> requested = request.items() == null ? List.of() : request.items();
            items = requested.stream().filter(i -> i.quantity() > 0)
                    .peek(i -> {
                        if (!productIds.contains(i.productId())) {
                            throw new ApiException(ErrorCode.PRODUCT_NOT_FOUND);
                        }
                    })
                    .map(i -> new CommentItem(i.productId(), i.quantity())).toList();
            if (items.isEmpty()) {
                throw new ApiException(ErrorCode.COMMENT_RESOLVE_EMPTY);
            }
        }
        LocalDateTime now = LocalDateTime.now(clock);
        comment.resolve(items, now);
        commentRepository.flush();
        commentSync.reapplyLocked(g, now);
    }

    /** 판매자가 정한 해석을 지우고 자동 해석으로 되돌린다 */
    @Transactional
    public void clearResolution(Long groupBuyId, Long commentId) {
        GroupBuy g = groupBuyService.lock(groupBuyId);
        comment(g, commentId).clearResolution();
        commentRepository.flush();
        commentSync.reapplyLocked(g, LocalDateTime.now(clock));
    }

    private BandComment comment(GroupBuy g, Long commentId) {
        return commentRepository.findByIdAndGroupBuyId(commentId, g.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.COMMENT_NOT_FOUND));
    }

    private static String typeLabel(ParseType type) {
        return switch (type) {
            case ORDER -> "주문";
            case CANCEL -> "취소";
            case REVIEW -> "확인 필요";
            case NOT_ORDER -> "주문 아님";
        };
    }

    private static String excludedLabel(CommentOrders.Excluded excluded) {
        return switch (excluded) {
            case SELLER -> "판매자 댓글";
            case ADMIN -> "관리자 댓글";
            case REMOVED -> "밴드에서 지워짐";
        };
    }
}
