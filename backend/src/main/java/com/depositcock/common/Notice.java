package com.depositcock.common;

import lombok.RequiredArgsConstructor;

/**
 * 서버가 만들어 화면에 보내는 안내 문구. 오류는 ErrorCode.
 * 값이 들어가는 문장은 %s·%d 자리에 순서대로 넣는다.
 */
@RequiredArgsConstructor
public enum Notice {

    // 입금 대조 결과 (상태 이름) — v1 그대로
    MATCH_AUTO("자동 매칭"),
    MATCH_SUGGESTED("추천"),
    MATCH_SUGGESTED_DIFF("추천 · 금액 차이 %s원"),
    MATCH_AMBIGUOUS("후보 %d명 - 직접 선택"),
    MATCH_UNRELATED("관련 없는 입금"),

    // 입금 대조: 관련 없는 입금의 확인 안내. 첫 자리는 "3번 " 처럼 주문번호 (없으면 빈칸)
    DEPOSIT_SAME_AS_LINKED("%s주문에 같은 입금자의 입금이 이미 연결됐습니다. 구매자가 두 번 보냈는지 확인하세요."),
    DEPOSIT_SAME_AS_PAID("입금 확인된 %s주문의 입금자와 같습니다. 구매자가 두 번 보냈는지 확인하세요."),
    DEPOSIT_SAME_AS_CANCELLED("취소된 %s주문의 입금자와 같습니다. 환불이 필요한지 확인하세요."),
    DEPOSIT_SAME_AS_SUGGESTED("%s주문에 같은 입금자의 다른 입금이 추천됐습니다. 나눠 보냈거나 두 번 보냈는지 확인하세요."),
    DEPOSIT_SAME_AS_MANUAL("거래내역 없이 입금 확정한 %s주문의 입금자와 같습니다. 같은 입금이면 이 주문에 연결하세요."),
    MATCH_CHECK_NEEDED("같은 구매자의 미입금 주문 %d건·입금 %d건이 있습니다. 짝이 맞는지 확인하세요."),
    MATCH_CHECK_TIME("주문(또는 금액 변경) %s %s에 입금돼서 1시간이 넘게 차이 납니다. 맞는 입금인지 확인하세요."),
    MATCH_TIME_GAP("%s %s %s 입금"),
    ACCOUNT_DIFFERENT("거래내역서의 계좌(%s)가 공구에 설정한 입금 계좌(%s)와 다릅니다. 다시 한번 확인해 주세요."),
    ACCOUNT_NOT_FOUND("거래내역서에서 \"%s\"를 찾지 못해 공구 입금 계좌와 같은 계좌인지 확인하지 못했습니다."),

    // 같은 자동 인식 문구가 여러 상품에 있을 때 (공구 화면 안내)
    KEYWORD_SHARED("'%s' 문구는 %s 상품에 같이 있습니다. 용량을 안 적은 댓글은 확인 필요로 갑니다.");

    private final String format;

    public String text(Object... args) {
        return args.length == 0 ? format : String.format(format, args);
    }
}
