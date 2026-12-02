package com.depositcock.customer;

import java.time.LocalDateTime;

import com.depositcock.order.DepositConfirmationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 구매자를 찾거나 새로 만든다. 공구 행을 잠근 트랜잭션 안에서 부른다 (댓글 반영은 한 번에 한 공구) */
@Component
@RequiredArgsConstructor
public class Customers {

    private final CustomerRepository repository;
    private final DepositConfirmationRepository confirmationRepository;

    @Transactional(propagation = Propagation.MANDATORY)
    public Customer find(String identityKey, String bandUserKey, String nickname, LocalDateTime now) {
        Customer customer = repository.findByIdentityKey(identityKey)
                .orElseGet(() -> repository.save(new Customer(identityKey, bandUserKey, nickname, now)));
        customer.rename(nickname);
        return customer;
    }

    /**
     * 주문이 하나도 남지 않은 구매자를 지운다 (공구 삭제 뒤). 지울 구매자를 가리키는 확정 기록의 연결은 먼저 비운다
     * (행 수정 일시를 남기려고, DepositConfirmationRepository)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public int deleteWithoutOrders(LocalDateTime now) {
        confirmationRepository.unlinkPreviousCustomersWithoutOrders(now);
        return repository.deleteWithoutOrders();
    }
}
