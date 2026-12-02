package com.depositcock.order;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import com.depositcock.common.BaseTimeEntity;
import com.depositcock.customer.Customer;
import com.depositcock.groupbuy.GroupBuy;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;

/**
 * 주문 1건 = 공구 하나에서 구매자 1명의 댓글 합계 (13-5-3). 입금·수령 상태는 주문 단위로 관리한다.
 * manual: 판매자가 직접 고친 주문 (댓글이 바뀌어도 자동으로 바꾸지 않음)
 */
@Entity
@DynamicUpdate
@Table(name = "customer_order")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CustomerOrder extends BaseTimeEntity {

    public static final int MAX_AMOUNT = 100_000_000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_buy_id")
    private GroupBuy groupBuy;

    @Column(nullable = false)
    private int orderNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @Setter
    private String nickname;
    @Setter
    private String unitAddress;
    @Setter
    private String depositorName;
    @Setter
    private String memo;

    @Column(nullable = false)
    private int itemsAmount;

    @Column(nullable = false)
    private int expectedAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Setter
    @Column(nullable = false)
    private boolean manual;

    @Column(nullable = false)
    private boolean pickedUp;
    private LocalDateTime pickedUpAt;

    @Column(nullable = false)
    private boolean refundRequired;
    private LocalDateTime refundedAt;

    @Column(nullable = false)
    private LocalDateTime orderedAt;

    /** 금액이 마지막으로 정해진 시각 (그 댓글 시각, 판매자가 고쳤으면 고친 시각). 입금 대조 1시간 규칙 기준 */
    private LocalDateTime amountSetAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    private LocalDateTime cancelledAt;

    @Enumerated(EnumType.STRING)
    private ChangeActor cancelledBy;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    @OrderBy("id")
    private List<OrderChange> changes = new ArrayList<>();

    /** 입금 확정 이력 (확정 취소도 지우지 않고 남김). 살아 있는 확정은 최대 1건 */
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    @OrderBy("id")
    private List<DepositConfirmation> confirmations = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<OrderItem> items = new ArrayList<>();

    public CustomerOrder(GroupBuy groupBuy, int orderNo, Customer customer, LocalDateTime orderedAt, LocalDateTime now) {
        this.groupBuy = groupBuy;
        this.orderNo = orderNo;
        this.customer = customer;
        this.status = OrderStatus.ORDERED;
        this.orderedAt = orderedAt;
        this.amountSetAt = orderedAt;
        this.updatedAt = now;
    }

    /** 상품별 수량 (상품 id → 수량) */
    public Map<Long, Integer> quantities() {
        Map<Long, Integer> map = new LinkedHashMap<>();
        items.forEach(i -> map.merge(i.getProduct().getId(), i.getQuantity(), Integer::sum));
        return map;
    }

    void addItem(OrderItem item) {
        items.add(item);
    }

    void removeItem(OrderItem item) {
        items.remove(item);
    }

    void fillAmount(int itemsAmount) {
        this.itemsAmount = itemsAmount;
        this.expectedAmount = itemsAmount;
    }

    void markAmountSet(LocalDateTime at) {
        this.amountSetAt = at;
    }

    void touch(LocalDateTime now) {
        this.updatedAt = now;
    }

    /** 주문이 바뀐 기록을 남긴다 */
    public void recordChange(String summary, ChangeActor actor, LocalDateTime now) {
        changes.add(new OrderChange(this, summary, actor, now));
        this.updatedAt = now;
    }

    public LocalDateTime getAmountSetAt() {
        return amountSetAt == null ? orderedAt : amountSetAt;
    }

    public boolean isActive() {
        return status == OrderStatus.ORDERED;
    }

    public DisplayStatus displayStatus() {
        if (status == OrderStatus.CANCELLED) {
            return DisplayStatus.CANCELLED;
        }
        if (pickedUp) {
            return DisplayStatus.PICKED_UP;
        }
        return isPaid() ? DisplayStatus.PAID : DisplayStatus.AWAITING_DEPOSIT;
    }

    /**
     * 댓글로 자동으로 바꿔도 되는 주문인지 (13-5-3): 판매자가 고치지 않았고, 입금 확정 전, 수령 전,
     * 판매자가 취소하지 않았음 (판매자가 취소한 주문은 댓글로 다시 살리지 않는다)
     */
    public boolean isAutoUpdatable() {
        return !manual && !isPaid() && !pickedUp && cancelledBy != ChangeActor.SELLER && refundedAt == null;
    }

    /** 입금 확정. 확정 기록을 새로 남기고 돌려준다 (depositRowId 는 직접 확정이면 null) */
    public DepositConfirmation confirmPaid(String depositorName, int amount, Long depositRowId, LocalDateTime now) {
        if (isPaid()) {
            throw new IllegalStateException("이미 입금 확정된 주문입니다: " + id);
        }
        DepositConfirmation confirmation = new DepositConfirmation(this, depositRowId, depositorName, amount, now);
        confirmations.add(confirmation);
        this.updatedAt = now;
        return confirmation;
    }

    /** 취소된 주문에 들어온 입금을 판매자가 확정함 → 입금 확정 + 환불 필요 (v1 2026-10-19) */
    public DepositConfirmation confirmPaidAfterCancel(String depositorName, int amount, Long depositRowId, LocalDateTime now) {
        DepositConfirmation confirmation = confirmPaid(depositorName, amount, depositRowId, now);
        this.refundRequired = true;
        return confirmation;
    }

    /** 입금 확정 취소. 기록은 남기고 취소 시각만 채운다. 취소된 주문이면 "환불 필요"도 거둔다 (확정이 잘못이었으므로) */
    public void cancelPaid(LocalDateTime now) {
        if (status == OrderStatus.CANCELLED) {
            this.refundRequired = false;
        }
        activeConfirmation().ifPresent(c -> c.cancel(now));
        this.updatedAt = now;
    }

    public Optional<DepositConfirmation> activeConfirmation() {
        return confirmations.stream().filter(DepositConfirmation::isActive).findFirst();
    }

    public void markPickedUp(boolean pickedUp, LocalDateTime now) {
        this.pickedUp = pickedUp;
        this.pickedUpAt = pickedUp ? now : null;
        this.updatedAt = now;
    }

    public void cancel(ChangeActor by, LocalDateTime now) {
        this.status = OrderStatus.CANCELLED;
        this.cancelledAt = now;
        this.cancelledBy = by;
        this.updatedAt = now;
        if (isPaid()) {
            this.refundRequired = true;
        }
    }

    /** 다시 살림 (댓글로 다시 주문, 또는 판매자가 [댓글대로 맞추기]) */
    public void reactivate(LocalDateTime now) {
        this.status = OrderStatus.ORDERED;
        this.cancelledAt = null;
        this.cancelledBy = null;
        this.updatedAt = now;
    }

    public void markRefunded(LocalDateTime now) {
        this.refundedAt = now;
        this.updatedAt = now;
    }

    /** 처리가 끝난 주문: 취소 + (환불 필요 없음 또는 환불 완료), 또는 수령 + 입금 확인 */
    public boolean isFinished() {
        if (status == OrderStatus.CANCELLED) {
            return !refundRequired || refundedAt != null;
        }
        return pickedUp && isPaid();
    }

    public int totalQuantity() {
        return items.stream().mapToInt(OrderItem::getQuantity).sum();
    }

    /** 상품·수량 한 줄: "양념게장 1.5KG 2개, 간장게장 1.5KG 1개" (확인 댓글 {주문내용}) */
    public String itemsText() {
        return items.stream().map(i -> i.getProductNameSnapshot() + " " + i.getQuantity() + "개")
                .collect(Collectors.joining(", "));
    }

    public Long getCustomerId() {
        return customer.getId();
    }

    public boolean isPaid() {
        return activeConfirmation().isPresent();
    }

    public LocalDateTime getPaidAt() {
        return activeConfirmation().map(DepositConfirmation::getConfirmedAt).orElse(null);
    }

    public String getPaidDepositorName() {
        return activeConfirmation().map(DepositConfirmation::getDepositorName).orElse(null);
    }

    public Integer getPaidAmount() {
        return activeConfirmation().map(DepositConfirmation::getAmount).orElse(null);
    }
}
