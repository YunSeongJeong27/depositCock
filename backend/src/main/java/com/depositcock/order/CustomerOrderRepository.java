package com.depositcock.order;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {

    List<CustomerOrder> findByGroupBuyIdOrderByOrderNoAsc(Long groupBuyId);

    /** 여러 공구(같은 입금 계좌를 쓰는 공구들)의 주문 */
    List<CustomerOrder> findByGroupBuyIdInOrderByGroupBuyIdAscOrderNoAsc(Collection<Long> groupBuyIds);

    Optional<CustomerOrder> findByIdAndGroupBuyId(Long id, Long groupBuyId);

    boolean existsByItemsProductId(Long productId);

    /** 이 구매자의 다른 입금 확정 주문 (별칭을 되돌려도 되는지 볼 때) */
    @Query("select o from CustomerOrder o where o.customer.id = :customerId and o.id <> :excludeId and exists"
            + " (select c from DepositConfirmation c where c.order = o and c.cancelledAt is null)")
    List<CustomerOrder> findOtherPaidOfCustomer(@Param("customerId") Long customerId, @Param("excludeId") Long excludeId);
}
