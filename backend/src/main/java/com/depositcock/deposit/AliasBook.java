package com.depositcock.deposit;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.depositcock.common.Texts;
import com.depositcock.order.CustomerOrder;
import com.depositcock.order.CustomerOrderRepository;
import com.depositcock.order.DepositConfirmation;
import com.depositcock.order.PaidAliasChange;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 입금자 별칭(입금자명 → 구매자) 기록과 되돌리기 (v1 그대로).
 * 입금 확정 때 별칭을 새로 만들었는지(CREATED)·바꿨는지(CHANGED)를 확정 기록에 남겨 두고,
 * 확정 취소·공구 삭제 때 그 확정이 한 것만 되돌린다.
 */
@Component
@RequiredArgsConstructor
public class AliasBook {

    private final DepositorAliasRepository aliasRepository;
    private final CustomerOrderRepository orderRepository;

    public void record(CustomerOrder order, DepositConfirmation confirmation, LocalDateTime now) {
        String name = Texts.squash(confirmation.getDepositorName());
        if (name.isEmpty()) {
            return;
        }
        Long customerId = order.getCustomerId();
        DepositorAlias alias = aliasRepository.findByDepositorName(name).orElse(null);
        if (alias == null) {
            aliasRepository.save(new DepositorAlias(name, customerId, now));
            confirmation.setAliasChange(PaidAliasChange.CREATED);
        } else if (!alias.getCustomerId().equals(customerId)) {
            confirmation.setAliasChange(PaidAliasChange.CHANGED);
            confirmation.setAliasPreviousCustomerId(alias.getCustomerId());
            alias.setCustomerId(customerId);
        }
    }

    /**
     * 이 확정이 만든 별칭은 지우고, 바꾼 별칭은 원래 구매자로 되돌린다. 다음 경우에는 그대로 둔다.
     * - 이 확정이 별칭을 건드리지 않았다
     * - 그 뒤에 별칭이 지워졌거나 다른 구매자로 바뀌었다
     * - 같은 입금자명으로 이 구매자에게 확정된 다른 주문(ignoredOrderIds 제외)이 아직 있다
     */
    public void undo(CustomerOrder order, Set<Long> ignoredOrderIds) {
        DepositConfirmation confirmation = order.activeConfirmation().orElse(null);
        if (confirmation == null || confirmation.getAliasChange() == null) {
            return;
        }
        String name = Texts.squash(confirmation.getDepositorName());
        DepositorAlias alias = aliasRepository.findByDepositorName(name).orElse(null);
        if (alias == null || !alias.getCustomerId().equals(order.getCustomerId())) {
            return;
        }
        boolean stillBacked = orderRepository.findOtherPaidOfCustomer(order.getCustomerId(), order.getId())
                .stream()
                .filter(o -> !ignoredOrderIds.contains(o.getId()))
                .anyMatch(o -> o.getPaidDepositorName() != null && Texts.squash(o.getPaidDepositorName()).equals(name));
        if (stillBacked) {
            return;
        }
        if (confirmation.getAliasChange() == PaidAliasChange.CHANGED && confirmation.getAliasPreviousCustomerId() != null) {
            alias.setCustomerId(confirmation.getAliasPreviousCustomerId());
        } else {
            aliasRepository.delete(alias);
        }
    }

    /** 공구 삭제: 그 공구의 입금 확정이 만든·바꾼 별칭을 되돌린다 (나중 확정부터 거꾸로) */
    public void undoAll(List<CustomerOrder> orders) {
        Set<Long> ids = orders.stream().map(CustomerOrder::getId).collect(Collectors.toSet());
        orders.stream()
                .filter(CustomerOrder::isPaid)
                .sorted(Comparator.comparing(CustomerOrder::getPaidAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(CustomerOrder::getId).reversed())
                .forEach(o -> undo(o, ids));
    }
}
