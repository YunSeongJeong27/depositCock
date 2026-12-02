package com.depositcock.order;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 판매자 화면에 보여주는 주문 상태. v1 2026-10-19 사용자 결정 그대로: "입금 대기 중"은 입금 여부를 아는 것처럼 보여서,
 * 판매자가 대조해서 입금 확정한 상태를 "주문 확정"이라 부른다.
 */
@Getter
@RequiredArgsConstructor
public enum DisplayStatus {
    AWAITING_DEPOSIT("입금 확인 전"),
    PAID("입금 확인"),
    PICKED_UP("수령 완료"),
    CANCELLED("취소됨");

    private final String label;
}
