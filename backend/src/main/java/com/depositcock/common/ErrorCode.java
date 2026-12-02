package com.depositcock.common;

import static org.springframework.http.HttpStatus.BAD_GATEWAY;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;
import static org.springframework.http.HttpStatus.METHOD_NOT_ALLOWED;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.PAYLOAD_TOO_LARGE;
import static org.springframework.http.HttpStatus.TOO_MANY_REQUESTS;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * 오류 응답 문구 전체 (v1 2026-10-20 사용자 결정: 오류 문구는 이 enum 한 곳에서 관리).
 * 응답은 ProblemDetail 의 detail(문구) + code(이 enum 이름). 화면은 detail 을 그대로 보여 준다.
 * 문구 안의 %s(글자)·%d(숫자)는 ApiException 을 만들 때 넘긴 값으로 채운다 (String.format).
 * 입력값 검사도 이 enum 으로: 어노테이션 message 에 이름만 적으면 (@NotBlank(message = "TITLE_REQUIRED"))
 * ApiExceptionHandler 가 그 이름의 문구·code 로 응답한다. 없는 이름을 적으면 ErrorCodeNamesTest 가 잡는다.
 */
@RequiredArgsConstructor
public enum ErrorCode {

    // ---- 공통 ----
    INVALID_INPUT(BAD_REQUEST, "입력값을 확인해 주세요."),
    INVALID_REQUEST_BODY(BAD_REQUEST, "요청 내용을 읽을 수 없습니다. 새로고침한 뒤 다시 시도해 주세요."),
    REQUEST_NOT_FOUND(NOT_FOUND, "요청한 주소를 찾을 수 없습니다. 주소를 확인해 주세요."),
    REQUEST_NOT_SUPPORTED(METHOD_NOT_ALLOWED, "지원하지 않는 요청입니다. 새로고침한 뒤 다시 시도해 주세요."),
    UPLOAD_TOO_LARGE(PAYLOAD_TOO_LARGE, "파일은 1개당 10MB이고 한 번에 50MB까지 올릴 수 있습니다."),
    CONCURRENT_UPDATE(CONFLICT, "다른 곳에서 같은 내용을 먼저 바꿨습니다. 새로고침한 뒤 다시 시도해 주세요."),
    DATA_CONFLICT(CONFLICT, "저장하지 못했습니다. 이미 같은 데이터가 있거나 동시에 저장되었습니다. 새로고침한 뒤 다시 시도해 주세요."),
    INTERNAL_ERROR(INTERNAL_SERVER_ERROR, "오류가 발생했습니다. 잠시 후 다시 시도해 주세요."),
    LOCAL_ONLY(FORBIDDEN, "입금콕 화면에서만 쓸 수 있는 요청입니다. 이 PC 에서 입금콕 화면을 새로고침한 뒤 다시 시도해 주세요."),

    // ---- 밴드 연결 (8-5 오류 처리, 13-5-5) ----
    BAND_TOKEN_REQUIRED(BAD_REQUEST, "밴드 연결이 필요합니다. [설정]에서 밴드 토큰을 넣어 주세요."),
    BAND_TOKEN_INVALID(BAD_REQUEST, "밴드 토큰이 맞지 않거나 만료됐습니다. 밴드 개발자센터 [밴드 계정 연동]에서 토큰을 다시 받아 [설정]에 넣어 주세요."),
    BAND_COOLDOWN(TOO_MANY_REQUESTS, "밴드 서버가 짧은 간격의 호출을 막았습니다 (쿨타임). 잠시 뒤 다시 시도해 주세요."),
    BAND_QUOTA(TOO_MANY_REQUESTS, "밴드 API 사용 한도를 넘었습니다 (%d %s). 잠시 뒤 다시 시도해 주세요."),
    BAND_NOT_ACCESSIBLE(BAD_REQUEST, "이 밴드에 접근할 수 없습니다 (%d %s). 밴드 개발자센터 [밴드 계정 연동]에서 이 밴드를 골랐는지 확인해 주세요."),
    BAND_NO_PERMISSION(BAD_REQUEST, "밴드 권한이 없습니다 (%d %s). 밴드 리더의 권한 설정을 확인해 주세요."),
    BAND_TEXT_TOO_LONG(BAD_REQUEST, "댓글 글자 수가 밴드 한도를 넘었습니다. 문구를 줄여 주세요."),
    BAND_ERROR(BAD_GATEWAY, "밴드 서버가 오류를 돌려줬습니다 (%d %s)."),
    BAND_UNREACHABLE(BAD_GATEWAY, "밴드 서버에 연결하지 못했습니다. 인터넷 연결을 확인해 주세요."),
    BAND_RESPONSE_UNREADABLE(BAD_GATEWAY, "밴드 서버 응답을 읽지 못했습니다."),
    BAND_CURSOR_INVALID(BAD_REQUEST, "목록 다음 페이지 정보가 맞지 않습니다. 처음부터 다시 불러와 주세요."),

    // ---- 설정 ----
    SYNC_INTERVAL_RANGE(BAD_REQUEST, "새 댓글 가져오기 주기는 30초~60분(3,600초)으로 정해 주세요."),
    CALL_INTERVAL_RANGE(BAD_REQUEST, "밴드 API 호출 간격은 1~60초로 정해 주세요."),
    TEMPLATE_REQUIRED(BAD_REQUEST, "확인 댓글 문구를 입력해 주세요."),
    TEMPLATE_TOO_LONG(BAD_REQUEST, "확인 댓글 문구는 1,000자까지 입력할 수 있습니다."),
    TOKEN_REQUIRED(BAD_REQUEST, "밴드 토큰을 붙여 넣어 주세요."),
    TOKEN_TOO_LONG(BAD_REQUEST, "밴드 토큰이 너무 깁니다. 토큰만 복사해 붙여 넣어 주세요."),

    // ---- 공구 ----
    GROUP_BUY_NOT_FOUND(NOT_FOUND, "공구를 찾을 수 없습니다."),
    GROUP_BUY_POST_TAKEN(CONFLICT, "이 밴드 글은 이미 '%s' 공구로 등록되어 있습니다."),
    CLOSE_AT_PASSED(BAD_REQUEST, "마감 일시가 지났습니다. 마감 일시를 바꾼 뒤 다시 열어 주세요."),
    PRODUCT_REQUIRED(BAD_REQUEST, "상품을 1개 이상 넣어 주세요."),
    PRODUCT_ID_NOT_FOUND(BAD_REQUEST, "상품을 찾을 수 없습니다: %s"),
    PRODUCT_HAS_ORDERS(BAD_REQUEST, "'%s' 상품은 주문이 있어 삭제할 수 없습니다."),
    PRODUCT_SIZE_INVALID(BAD_REQUEST, "'%s' 상품의 용량을 읽지 못했습니다. 숫자와 단위로 적어 주세요. 예: 1.5KG, 500g, 1L"),
    GROUP_BUY_CLOSED(BAD_REQUEST, "마감된 공구는 댓글을 가져오지 않습니다. 다시 열면 가져옵니다."),
    COMMENTS_PURGED(BAD_REQUEST, "댓글 원문을 지운 공구라 댓글을 더 가져오지 않습니다."),
    PURGE_ONLY_CLOSED(BAD_REQUEST, "댓글 원문은 공구를 마감한 뒤에 지울 수 있습니다."),
    REOPEN_AFTER_PURGE(BAD_REQUEST, "댓글 원문을 지운 공구는 다시 열 수 없습니다."),
    SYNC_BUSY(CONFLICT, "이 공구의 댓글을 가져오는 중입니다. 잠시 뒤 다시 눌러 주세요."),

    // ---- 댓글 ----
    COMMENT_NOT_FOUND(NOT_FOUND, "댓글을 찾을 수 없습니다."),
    COMMENT_RESOLVE_EMPTY(BAD_REQUEST, "상품과 수량을 1개 이상 넣거나 [주문 아님]을 눌러 주세요."),

    // ---- 주문 ----
    ORDER_NOT_FOUND(NOT_FOUND, "주문을 찾을 수 없습니다."),
    ORDER_CANCELLED(BAD_REQUEST, "취소된 주문입니다."),
    ORDER_ALREADY_CANCELLED(BAD_REQUEST, "이미 취소된 주문입니다."),
    PICKED_UP_UNCHECK_FIRST(BAD_REQUEST, "수령 완료된 주문입니다. 취소하려면 수령 체크를 먼저 해제해 주세요."),
    REFUND_NOT_REQUIRED(BAD_REQUEST, "환불이 필요한 주문이 아닙니다."),
    ALREADY_REFUNDED(BAD_REQUEST, "이미 환불 완료된 주문입니다."),
    CANCELLED_CANNOT_EDIT(BAD_REQUEST, "취소된 주문은 바꿀 수 없습니다. 댓글대로 다시 살리려면 [댓글대로 맞추기]를 눌러 주세요."),
    PICKED_UP_CANNOT_EDIT(BAD_REQUEST, "수령 완료된 주문은 바꿀 수 없습니다."),
    PAID_CANNOT_EDIT(BAD_REQUEST, "입금 확정된 주문입니다. 바꾸려면 먼저 입금 확정을 취소해 주세요."),
    REFUNDED_CANNOT_EDIT(BAD_REQUEST, "환불 완료된 주문은 바꿀 수 없습니다."),
    NO_CHANGE(BAD_REQUEST, "바뀐 내용이 없습니다."),
    QUANTITY_REQUIRED_FOR_CHANGE(BAD_REQUEST, "상품 수량을 1개 이상 넣어 주세요. 주문을 없애려면 주문 취소를 눌러 주세요."),
    COMMENT_TOTAL_EMPTY(BAD_REQUEST, "이 구매자의 댓글에 남은 주문이 없습니다. 주문을 없애려면 주문 취소를 눌러 주세요."),
    ORDER_AMOUNT_TOO_LARGE(BAD_REQUEST, "주문 금액이 너무 큽니다. 수량을 확인해 주세요."),
    PRODUCT_NOT_FOUND(BAD_REQUEST, "상품을 찾을 수 없습니다."),

    // ---- 확인 댓글 ----
    REPLY_NOT_FOUND(NOT_FOUND, "확인 댓글을 찾을 수 없습니다."),
    REPLY_NOT_EDITABLE(BAD_REQUEST, "보내기 전이거나 보내지 못한 확인 댓글만 고치거나 건너뛸 수 있습니다."),
    REPLY_NOT_SENT(BAD_REQUEST, "밴드에 보낸 확인 댓글이 아닙니다."),
    REPLY_COMMENT_NOT_FOUND(BAD_REQUEST, "밴드에서 이 확인 댓글을 아직 찾지 못했습니다. [지금 가져오기]를 누른 뒤 다시 시도해 주세요."),
    REPLY_ALREADY_REMOVED(BAD_REQUEST, "이미 밴드에서 지운 확인 댓글입니다."),
    REPLY_BODY_REQUIRED(BAD_REQUEST, "확인 댓글 내용을 입력해 주세요."),
    REPLY_BODY_TOO_LONG(BAD_REQUEST, "확인 댓글은 2,000자까지 입력할 수 있습니다."),
    REPLY_NOTHING_SELECTED(BAD_REQUEST, "보낼 확인 댓글을 골라 주세요."),

    // ---- 입금 대조 (v1 그대로) ----
    STATEMENT_HEADER_MISMATCH(BAD_REQUEST, "거래내역 헤더 설정이 잘못됐습니다. [설정] > [입금 대조 은행 설정]에서 '%s'의 헤더(컬럼)명을 파일에 맞게 고친 뒤 다시 올려 주세요. 파일에서 못 찾은 헤더(컬럼)명: %s"),
    STATEMENT_PDF_NO_TEXT(BAD_REQUEST, "글자를 읽을 수 없는 PDF입니다. 글자가 그림으로 된 PDF는 읽지 못합니다. 엑셀로 받아 올려 주세요."),
    STATEMENT_FILE_PASSWORD_REQUIRED(BAD_REQUEST, "암호가 걸린 파일입니다. 파일 비밀번호를 입력하고 다시 올려 주세요."),
    STATEMENT_FILE_PASSWORD_WRONG(BAD_REQUEST, "파일 비밀번호가 맞지 않습니다. 다시 확인해 주세요."),
    STATEMENT_PDF_UNREADABLE(BAD_REQUEST, "PDF 파일을 읽을 수 없습니다. 파일이 손상되었는지 확인해 주세요."),
    STATEMENT_PDF_TOO_MANY_PAGES(BAD_REQUEST, "PDF는 %d쪽까지 읽을 수 있습니다. 조회 기간을 줄여서 받아 주세요."),
    STATEMENT_EXCEL_UNREADABLE(BAD_REQUEST, "엑셀 파일을 읽을 수 없습니다. 파일이 손상되지 않았는지 확인해 주세요."),
    STATEMENT_GIVEN_COLUMNS_NOT_FOUND(BAD_REQUEST, "위쪽 %3$d줄 안에서 지정한 헤더(컬럼)를 찾지 못했습니다. 헤더(컬럼)명을 다시 확인해 주세요. 입금자명 헤더(컬럼): %1$s · 금액 헤더(컬럼): %2$s"),
    STATEMENT_COLUMNS_NOT_FOUND(BAD_REQUEST, "입금자명·금액 헤더(컬럼)를 자동으로 찾지 못했습니다. 은행마다 헤더(컬럼)명이 달라서 그렇습니다. "
            + "아래에서 입금자명 헤더(컬럼)와 금액 헤더(컬럼)를 직접 골라주세요."),
    FILE_REQUIRED(BAD_REQUEST, "파일을 선택해 주세요."),
    FILE_UNREADABLE(BAD_REQUEST, "파일을 읽을 수 없습니다."),
    UPLOAD_NOT_FOUND(NOT_FOUND, "업로드를 찾을 수 없습니다."),
    UPLOAD_IN_USE(BAD_REQUEST, "확정에 쓴 입금이 들어 있는 업로드는 지울 수 없습니다. 먼저 해당 입금 확정을 취소해 주세요."),
    DEPOSIT_OR_ORDER_NOT_FOUND(BAD_REQUEST, "입금 또는 주문을 찾을 수 없습니다."),
    DEPOSIT_ALREADY_USED(BAD_REQUEST, "'%s %d원' 입금은 이미 다른 주문에 확정되었습니다."),
    ORDER_CANNOT_CONFIRM(BAD_REQUEST, "%d번 주문은 입금 확정할 수 없는 상태입니다."),
    DEPOSIT_HANDLED(BAD_REQUEST, "'%s %d원' 입금은 이미 처리 완료된 입금입니다. 되돌린 뒤 확정해 주세요."),
    DEPOSIT_NOT_FOUND(NOT_FOUND, "입금을 찾을 수 없습니다."),
    DEPOSIT_CONFIRMED_CANNOT_HANDLE(BAD_REQUEST, "확정한 입금은 처리 완료로 옮길 수 없습니다. 먼저 입금 확정을 취소해 주세요."),
    CANNOT_CONFIRM(BAD_REQUEST, "입금 확정할 수 없는 상태입니다."),
    NOT_PAID(BAD_REQUEST, "입금 확정된 주문이 아닙니다."),
    REFUNDED_CANNOT_UNCONFIRM(BAD_REQUEST, "환불 완료된 주문은 입금 확정을 취소할 수 없습니다."),
    ALIAS_NOT_FOUND(NOT_FOUND, "별칭을 찾을 수 없습니다."),
    BANK_HEADER_NOT_FOUND(NOT_FOUND, "은행 헤더(컬럼) 설정을 찾을 수 없습니다."),
    STATEMENT_BANK_TYPE_MISSING(BAD_REQUEST, "'%s' %s 헤더(컬럼)명이 아직 없습니다. [설정] > [입금 대조 은행 설정]에서 추가한 뒤 다시 올려 주세요."),

    // ---- 입력값 검사 (DTO 어노테이션 message 에 이름을 적음) ----
    TITLE_REQUIRED(BAD_REQUEST, "공구 제목을 입력해 주세요."),
    TITLE_TOO_LONG(BAD_REQUEST, "공구 제목은 200자까지 입력할 수 있습니다."),
    BAND_KEY_REQUIRED(BAD_REQUEST, "밴드를 골라 주세요."),
    POST_KEY_REQUIRED(BAD_REQUEST, "공구 글을 골라 주세요."),
    PRODUCTS_MISSING(BAD_REQUEST, "상품 목록이 없습니다."),
    PRODUCT_NAME_REQUIRED(BAD_REQUEST, "상품 이름을 입력해 주세요."),
    PRODUCT_NAME_TOO_LONG(BAD_REQUEST, "상품 이름은 200자까지 입력할 수 있습니다."),
    SIZE_TOO_LONG(BAD_REQUEST, "용량은 50자까지 입력할 수 있습니다."),
    PRICE_RANGE(BAD_REQUEST, "가격은 0원~1억 원으로 넣어 주세요."),
    STOCK_LIMIT_MIN(BAD_REQUEST, "준비 수량은 1개 이상이어야 합니다. 제한이 없으면 비워 두세요."),
    KEYWORD_TOO_LONG(BAD_REQUEST, "자동 인식 문구는 100자까지 입력할 수 있습니다."),
    KEYWORDS_TOO_MANY(BAD_REQUEST, "자동 인식 문구는 상품마다 50개까지 넣을 수 있습니다."),
    BANK_NAME_REQUIRED(BAD_REQUEST, "은행 이름을 입력해 주세요."),
    BANK_NAME_TOO_LONG(BAD_REQUEST, "은행 이름이 너무 깁니다."),
    ACCOUNT_NUMBER_TOO_LONG(BAD_REQUEST, "계좌번호가 너무 깁니다."),
    ACCOUNT_HOLDER_TOO_LONG(BAD_REQUEST, "예금주는 50자까지 입력할 수 있습니다."),
    ADMIN_NAMES_TOO_LONG(BAD_REQUEST, "관리자 닉네임은 500자까지 입력할 수 있습니다."),
    QUANTITY_RANGE(BAD_REQUEST, "수량은 0~9,999개로 넣어 주세요."),
    DEPOSITOR_NAME_REQUIRED(BAD_REQUEST, "입금자명을 입력해 주세요."),
    DEPOSITOR_NAME_TOO_LONG(BAD_REQUEST, "입금자명이 너무 깁니다."),
    NICKNAME_TOO_LONG(BAD_REQUEST, "닉네임이 너무 깁니다."),
    UNIT_ADDRESS_TOO_LONG(BAD_REQUEST, "동·호수는 100자까지 입력할 수 있습니다."),
    MEMO_TOO_LONG(BAD_REQUEST, "메모는 1,000자까지 입력할 수 있습니다."),
    AMOUNT_MIN(BAD_REQUEST, "금액은 0원 이상이어야 합니다."),
    AMOUNT_REQUIRED(BAD_REQUEST, "입금액을 숫자로 입력해 주세요."),
    DEPOSIT_NOT_CHOSEN(BAD_REQUEST, "입금을 골라 주세요."),
    ORDER_NOT_CHOSEN(BAD_REQUEST, "주문을 골라 주세요."),
    CONFIRM_NOTHING_SELECTED(BAD_REQUEST, "확정할 입금을 골라 주세요."),
    COLUMN_NAME_TOO_LONG(BAD_REQUEST, "헤더(컬럼)명은 100자까지 입력할 수 있습니다."),
    NAME_COLUMN_REQUIRED(BAD_REQUEST, "입금자명 헤더(컬럼)명을 입력해 주세요."),
    AMOUNT_COLUMN_REQUIRED(BAD_REQUEST, "입금액 헤더(컬럼)명을 입력해 주세요."),
    DATE_COLUMN_REQUIRED(BAD_REQUEST, "거래일시 헤더(컬럼)명을 입력해 주세요."),
    FILE_TYPE_REQUIRED(BAD_REQUEST, "파일 종류를 골라 주세요.");

    @Getter
    private final HttpStatus status;
    private final String format;

    /** 입력값 검사 어노테이션의 message(이 enum 이름)로 찾는다. 이름이 없거나 틀리면 INVALID_INPUT */
    public static ErrorCode fromName(String name) {
        if (name == null) {
            return INVALID_INPUT;
        }
        try {
            return valueOf(name);
        } catch (IllegalArgumentException e) {
            return INVALID_INPUT;
        }
    }

    /** 문구. 값이 있으면 %s·%d 자리를 채운다 */
    public String message(Object... args) {
        return args.length == 0 ? format : String.format(format, args);
    }
}
