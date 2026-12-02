package com.depositcock.reply;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ReplyStatus {
    DRAFT("보내기 전"),
    QUEUED("보내는 중"),
    SENT("보냄"),
    FAILED("보내지 못함"),
    /** 판매자가 건너뜀, 또는 주문이 바뀌어 필요 없어짐 */
    SKIPPED("건너뜀");

    private final String label;

    public boolean isPending() {
        return this == DRAFT || this == FAILED;
    }
}
