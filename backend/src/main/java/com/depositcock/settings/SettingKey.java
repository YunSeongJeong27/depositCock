package com.depositcock.settings;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 설정 키와 처음 값 (docs/v2/design.md 13-5-4·13-5-5·13-5-6). 처음 값이 null 이면 넣기 전까지 없음.
 * 확인 댓글 문구에 넣을 수 있는 값: {닉네임} {주문내용} {금액} {계좌} {공구}
 */
@Getter
@RequiredArgsConstructor
public enum SettingKey {

    /** 밴드 access token (방식 B: [밴드 계정 연동]으로 받은 토큰). 화면·로그에 그대로 보이지 않게 한다 */
    BAND_TOKEN("band.token", null),
    /** 토큰을 넣을 때 사용자 정보 조회로 받은 판매자 이름 (설정 화면 표시용) */
    BAND_USER_NAME("band.user_name", null),
    BAND_USER_KEY("band.user_key", null),
    /** 새 댓글 가져오기 주기 (초). 2026-12-02 Q1: 기본 1분, 판매자가 바꿀 수 있게 */
    SYNC_INTERVAL_SECONDS("sync.interval_seconds", "60"),
    /** 밴드 API 호출 사이 최소 간격 (초). JS 예제 문서 "10초 정도의 시간 간격" (9장) */
    CALL_INTERVAL_SECONDS("band.call_interval_seconds", "10"),

    REPLY_ORDER_ENABLED("reply.order.enabled", "true"),
    REPLY_ORDER_TEMPLATE("reply.order.template", "{닉네임}님 {주문내용} 주문 확인했습니다. 입금하실 금액은 {금액}입니다. {계좌}"),
    REPLY_CANCEL_ENABLED("reply.cancel.enabled", "true"),
    REPLY_CANCEL_TEMPLATE("reply.cancel.template", "{닉네임}님 주문 취소 확인했습니다."),
    REPLY_PAID_ENABLED("reply.paid.enabled", "true"),
    REPLY_PAID_TEMPLATE("reply.paid.template", "{닉네임}님 {금액} 입금 확인했습니다. 감사합니다.");

    private final String key;
    private final String defaultValue;
}
