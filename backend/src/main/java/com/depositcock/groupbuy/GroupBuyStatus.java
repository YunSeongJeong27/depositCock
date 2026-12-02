package com.depositcock.groupbuy;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 공구 상태. 화면에 보일 이름은 서버가 정해서 statusLabel 로 보낸다 */
@Getter
@RequiredArgsConstructor
public enum GroupBuyStatus {
    /** 댓글을 가져와 집계하는 중 */
    OPEN("주문 받는 중"),
    /** 마감: 댓글을 더 가져오지 않음 (입금 대조·수령 체크는 계속) */
    CLOSED("마감");

    private final String label;
}
