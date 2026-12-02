package com.depositcock.customer;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByIdentityKey(String identityKey);

    /** 주문이 하나도 남지 않은 구매자를 지운다 (공구 삭제 뒤, 개인정보 파기). 별칭·확인 댓글은 DB 에서 함께 지워짐 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Customer c where not exists (select o.id from CustomerOrder o where o.customer = c)")
    int deleteWithoutOrders();
}
