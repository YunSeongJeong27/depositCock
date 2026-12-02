package com.depositcock.commentorder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import com.depositcock.band.BandText;
import com.depositcock.commentorder.OrderAggregator.CustomerTotal;
import com.depositcock.customer.Customer;
import com.depositcock.customer.Customers;
import com.depositcock.groupbuy.GroupBuy;
import com.depositcock.groupbuy.Product;
import com.depositcock.order.ChangeActor;
import com.depositcock.order.CustomerOrder;
import com.depositcock.order.CustomerOrderRepository;
import com.depositcock.order.OrderItems;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 저장된 댓글을 해석·집계하고 주문에 반영한다 (docs/v2/design.md 13-5-2·13-5-3).
 * 밴드 API 를 부르지 않는다: 가져오기 뒤, 상품·문구를 바꾼 뒤, 판매자가 댓글 해석을 정한 뒤 모두 이것을 부른다.
 */
@Component
@RequiredArgsConstructor
public class CommentOrders {

    private final CustomerOrderRepository orderRepository;
    private final Customers customers;

    /** 왜 집계에서 뺐는지 */
    public enum Excluded { REMOVED, SELLER, ADMIN }

    /**
     * 공구 댓글 해석 결과.
     *
     * @param parses   댓글 id → 해석 (판매자가 정한 해석이 있으면 그것)
     * @param excluded 댓글 id → 집계에서 뺀 이유 (밴드에서 지움·판매자 본인·관리자)
     * @param totals   구매자별 합계 (customerKey → 합계)
     */
    public record Analysis(Map<Long, CommentParse> parses, Map<Long, Excluded> excluded,
                           Map<String, CustomerTotal> totals, int reviewCount) {

        /** 판매자가 아직 정하지 않은 확인 필요 댓글 수 */
        public int pendingReviewCount() {
            return reviewCount;
        }
    }

    public record ApplyResult(int created, int changed, int cancelled) {
    }

    public static CommentParser parser(GroupBuy groupBuy) {
        List<CatalogProduct> catalog = groupBuy.sortedProducts().stream()
                .map(p -> new CatalogProduct(p.getId(), p.getSortOrder(), p.getName(), ProductSize.parse(p.getSizeText()),
                        p.keywordList()))
                .toList();
        return CommentParser.of(catalog, groupBuy.isNumberKeywords());
    }

    public Analysis analyze(GroupBuy groupBuy, List<BandComment> comments) {
        CommentParser parser = parser(groupBuy);
        Set<Long> productIds = groupBuy.getProducts().stream().map(Product::getId).collect(Collectors.toSet());
        List<String> admins = groupBuy.adminNameList();
        Map<Long, CommentParse> parses = new LinkedHashMap<>();
        Map<Long, Excluded> excluded = new HashMap<>();
        List<OrderAggregator.Input> inputs = new ArrayList<>();
        int reviews = 0;
        for (BandComment c : comments) {
            CommentParse manual = c.manualParse();
            CommentParse parse = manual != null ? onlyExisting(manual, productIds) : parser.parse(c.getContent());
            parses.put(c.getId(), parse);
            Excluded why = excludedReason(groupBuy, c, admins);
            if (why != null) {
                excluded.put(c.getId(), why);
                continue;
            }
            if (parse.type() == ParseType.REVIEW) {
                reviews++;
            }
            inputs.add(new OrderAggregator.Input(c.customerKey(), c.getAuthorName(), c.getCommentedAt(), parse));
        }
        Map<String, CustomerTotal> totals = new LinkedHashMap<>();
        OrderAggregator.aggregate(inputs).forEach(t -> totals.put(t.customerKey(), t));
        return new Analysis(parses, excluded, totals, reviews);
    }

    /** 판매자 본인 댓글(확인 댓글 포함)·관리자 댓글·밴드에서 지운 댓글은 집계에서 뺀다 */
    public static Excluded excludedReason(GroupBuy groupBuy, BandComment c, List<String> admins) {
        if (c.isRemoved()) {
            return Excluded.REMOVED;
        }
        if (isSeller(groupBuy, c)) {
            return Excluded.SELLER;
        }
        String name = c.getAuthorName() == null ? "" : c.getAuthorName().trim();
        return admins.stream().anyMatch(a -> a.equals(name)) ? Excluded.ADMIN : null;
    }

    /** 판매자 본인 댓글: user_key 가 같음. 댓글에 user_key 가 없으면 이름으로 비교 (8-4·13-5-2) */
    public static boolean isSeller(GroupBuy groupBuy, BandComment c) {
        if (c.getAuthorUserKey() != null && groupBuy.getSellerUserKey() != null) {
            return c.getAuthorUserKey().equals(groupBuy.getSellerUserKey());
        }
        return groupBuy.getSellerName() != null && !groupBuy.getSellerName().isBlank()
                && groupBuy.getSellerName().trim().equals(c.getAuthorName() == null ? "" : c.getAuthorName().trim());
    }

    /** 판매자가 정한 해석 중 지금은 없는 상품은 뺀다 (상품을 지운 경우) */
    private static CommentParse onlyExisting(CommentParse manual, Set<Long> productIds) {
        if (manual.type() != ParseType.ORDER) {
            return manual;
        }
        List<CommentItem> items = manual.items().stream().filter(i -> productIds.contains(i.productId())).toList();
        return items.isEmpty() ? CommentParse.notOrder("") : CommentParse.order(items, manual.memo());
    }

    /**
     * 집계를 주문에 반영한다. 공구 행을 잠근 트랜잭션 안에서 부른다.
     * - 주문이 없는 구매자: 합계가 있으면 새 주문
     * - 자동으로 바꿔도 되는 주문(CustomerOrder.isAutoUpdatable): 합계대로 바꾸고, 합계가 0 이면 취소, 다시 생기면 다시 살림
     * - 나머지(입금 확정·수령·판매자가 고침·판매자가 취소): 건드리지 않는다. 화면에 "댓글과 다름"으로 보인다
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public ApplyResult apply(GroupBuy groupBuy, Analysis analysis, LocalDateTime now) {
        Map<Long, Product> products = new HashMap<>();
        groupBuy.getProducts().forEach(p -> products.put(p.getId(), p));
        Map<String, CustomerOrder> orders = new LinkedHashMap<>();
        orderRepository.findByGroupBuyIdOrderByOrderNoAsc(groupBuy.getId())
                .forEach(o -> orders.put(o.getCustomer().getIdentityKey(), o));
        int created = 0;
        int changed = 0;
        int cancelled = 0;
        for (CustomerTotal total : analysis.totals().values()) {
            CustomerOrder order = orders.remove(total.customerKey());
            Map<Long, Integer> wanted = existing(total.items(), products);
            if (order == null) {
                if (wanted.isEmpty()) {
                    continue;
                }
                createOrder(groupBuy, total, wanted, products, now);
                created++;
                continue;
            }
            order.getCustomer().rename(total.authorName());
            switch (follow(order, wanted, total, products, now)) {
                case CHANGED -> changed++;
                case CANCELLED -> cancelled++;
                default -> {
                }
            }
        }
        // 댓글이 하나도 남지 않은 구매자의 주문 (구매자가 댓글을 지움)
        for (CustomerOrder order : orders.values()) {
            if (follow(order, Map.of(), null, products, now) == Outcome.CANCELLED) {
                cancelled++;
            }
        }
        return new ApplyResult(created, changed, cancelled);
    }

    private enum Outcome { NONE, CHANGED, CANCELLED }

    private Outcome follow(CustomerOrder order, Map<Long, Integer> wanted, CustomerTotal total,
                           Map<Long, Product> products, LocalDateTime now) {
        if (!order.isAutoUpdatable()) {
            return Outcome.NONE;
        }
        LocalDateTime at = total == null || total.lastChangeAt() == null ? now : total.lastChangeAt();
        if (wanted.isEmpty()) {
            if (!order.isActive()) {
                return Outcome.NONE;
            }
            order.cancel(ChangeActor.COMMENT, now);
            order.recordChange("댓글로 취소", ChangeActor.COMMENT, now);
            return Outcome.CANCELLED;
        }
        boolean revived = !order.isActive();
        if (revived) {
            order.reactivate(now);
        }
        List<String> changes = OrderItems.apply(order, wanted, products, at, now);
        if (total != null) {
            fillFromComments(order, total);
        }
        if (!revived && changes.isEmpty()) {
            return Outcome.NONE;
        }
        String summary = (revived ? "댓글로 다시 주문" : "댓글로 변경") + (changes.isEmpty() ? "" : ": " + String.join(", ", changes));
        order.recordChange(summary, ChangeActor.COMMENT, now);
        return Outcome.CHANGED;
    }

    private void createOrder(GroupBuy groupBuy, CustomerTotal total, Map<Long, Integer> wanted, Map<Long, Product> products,
                             LocalDateTime now) {
        String userKey = total.customerKey().startsWith("u:") ? total.customerKey().substring(2) : null;
        Customer customer = customers.find(total.customerKey(), userKey, total.authorName(), now);
        LocalDateTime orderedAt = total.firstOrderAt() == null ? now : total.firstOrderAt();
        CustomerOrder order = new CustomerOrder(groupBuy, groupBuy.nextOrderNo(), customer, orderedAt, now);
        fillFromComments(order, total);
        OrderItems.apply(order, wanted, products, total.lastChangeAt() == null ? orderedAt : total.lastChangeAt(), now);
        orderRepository.save(order);
    }

    /** 밴드 이름에서 동·호수를 떼어 닉네임·동호수로, 댓글 메모를 주문 메모로 (판매자가 고치지 않은 주문만) */
    private static void fillFromComments(CustomerOrder order, CustomerTotal total) {
        CommentNickname split = CommentNickname.split(total.authorName());
        order.setNickname(cut(split.nickname(), 200));
        order.setUnitAddress(split.unitAddress() == null ? null : cut(split.unitAddress(), 100));
        String memo = total.memo() == null || total.memo().isBlank() ? null : cut(total.memo(), 1000);
        order.setMemo(memo);
    }

    private static Map<Long, Integer> existing(Map<Long, Integer> items, Map<Long, Product> products) {
        Map<Long, Integer> wanted = new LinkedHashMap<>();
        items.forEach((id, q) -> {
            if (products.containsKey(id) && q > 0) {
                wanted.put(id, q);
            }
        });
        return wanted;
    }

    /** 주문과 댓글 합계가 다른지 (자동으로 안 바꾸는 주문의 "댓글과 다름" 표시) */
    public static boolean differs(CustomerOrder order, CustomerTotal total) {
        Map<Long, Integer> fromComments = total == null ? Map.of() : total.items();
        Map<Long, Integer> current = order.isActive() ? order.quantities() : Map.of();
        return !Objects.equals(new HashMap<>(fromComments), new HashMap<>(current));
    }

    /** 확인 댓글을 찾을 때 쓰는 본문 비교 값 (태그·띄어쓰기 무시) */
    public static String normalizedText(String content) {
        return BandText.plain(content).replaceAll("\\s+", "");
    }

    private static String cut(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
