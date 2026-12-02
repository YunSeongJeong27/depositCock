package com.depositcock.reply;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 확인 댓글 종류 (13-5-4) */
@Getter
@RequiredArgsConstructor
public enum ReplyKind {
    ORDER("주문 확인"),
    CANCEL("주문 취소 확인"),
    PAID("입금 확인");

    private final String label;
}
