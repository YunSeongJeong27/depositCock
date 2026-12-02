package com.depositcock.groupbuy;

import java.time.LocalDateTime;
import java.util.List;

import com.depositcock.order.OrderDtos.SellerOrder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class GroupBuyDtos {

    /** 상품 한 줄. 번호는 목록 순서 (1, 2, 3 …). keywords: 자동 인식 문구 (2026-12-02 Q2) */
    public record ProductRequest(
            Long id,
            @NotBlank(message = "PRODUCT_NAME_REQUIRED") @Size(max = 200, message = "PRODUCT_NAME_TOO_LONG") String name,
            @Size(max = 50, message = "SIZE_TOO_LONG") String sizeText,
            @Min(value = 0, message = "PRICE_RANGE") @Max(value = 100_000_000, message = "PRICE_RANGE") int unitPrice,
            @Min(value = 1, message = "STOCK_LIMIT_MIN") Integer stockLimit,
            @Size(max = 50, message = "KEYWORDS_TOO_MANY")
            List<@Size(max = 100, message = "KEYWORD_TOO_LONG") String> keywords) {
    }

    /**
     * 공구 등록·수정. bandKey·postKey·bandName·postSummary·postCreatedAt 은 등록 때만 쓴다 (수정 때는 무시).
     */
    public record GroupBuyRequest(
            @Size(max = 100, message = "BAND_KEY_REQUIRED") String bandKey,
            @Size(max = 200, message = "BAND_KEY_REQUIRED") String bandName,
            @Size(max = 100, message = "POST_KEY_REQUIRED") String postKey,
            String postSummary,
            LocalDateTime postCreatedAt,
            @NotBlank(message = "TITLE_REQUIRED") @Size(max = 200, message = "TITLE_TOO_LONG") String title,
            LocalDateTime closeAt,
            boolean numberKeywords,
            @Size(max = 50, message = "BANK_NAME_TOO_LONG") String bankName,
            @Size(max = 50, message = "ACCOUNT_NUMBER_TOO_LONG") String accountNumber,
            @Size(max = 50, message = "ACCOUNT_HOLDER_TOO_LONG") String accountHolder,
            @Size(max = 500, message = "ADMIN_NAMES_TOO_LONG") String adminNames,
            @Valid @NotNull(message = "PRODUCTS_MISSING")
            List<@NotNull(message = "PRODUCT_NAME_REQUIRED") ProductRequest> products) {
    }

    /**
     * @param sizeRecognized 용량을 읽었는지 (못 읽으면 용량으로 개수를 바꾸지 못함)
     * @param ordered        살아 있는 주문의 수량 합계
     * @param remaining      준비 수량 − 주문 수량 (음수면 초과). 준비 수량이 없으면 null
     */
    @Builder
    public record ProductResponse(Long id, int no, String name, String sizeText, boolean sizeRecognized, String displayName,
                                  int unitPrice, Integer stockLimit, int ordered, Integer remaining, List<String> keywords) {
    }

    @Builder
    public record GroupBuyResponse(
            Long id,
            String title,
            String bandKey,
            String bandName,
            String postKey,
            String postSummary,
            LocalDateTime postCreatedAt,
            GroupBuyStatus status,
            String statusLabel,
            LocalDateTime closeAt,
            boolean numberKeywords,
            String bankName,
            String accountNumber,
            String accountHolder,
            String adminNames,
            String sellerName,
            LocalDateTime lastSyncedAt,
            LocalDateTime lastSyncTriedAt,
            String syncError,
            LocalDateTime commentsPurgedAt,
            LocalDateTime createdAt,
            List<ProductResponse> products,
            /** 같은 문구가 여러 상품에 있다는 안내 */
            List<String> keywordNotices,
            /** 밴드 공구 글에 붙일 주문 방법 안내 문구 (13-5-1) */
            String guideText) {
    }

    /**
     * 공구 요약 숫자.
     *
     * @param reviewCount       판매자가 정해야 하는 댓글 수
     * @param mismatchCount     댓글과 다른 주문 수 (자동으로 안 바꾸는 주문)
     * @param pendingReplyCount 보내기 전 확인 댓글 수
     */
    @Builder
    public record Dashboard(int orderCount, int totalQuantity, long totalAmount, int paidCount, int unpaidCount,
                            int pickedUpCount, int refundPendingCount, int cancelledCount, int reviewCount,
                            int mismatchCount, long pendingReplyCount, int commentCount) {
    }

    @Builder
    public record GroupBuySummary(Long id, String title, String bandName, GroupBuyStatus status, String statusLabel,
                                  LocalDateTime closeAt, LocalDateTime createdAt, LocalDateTime lastSyncedAt,
                                  LocalDateTime lastSyncTriedAt, String syncError, Dashboard dashboard) {
    }

    /** 공구 상세 화면 한 번에: 공구 + 요약 + 주문 목록 */
    public record GroupBuyDetail(GroupBuyResponse groupBuy, Dashboard dashboard, List<SellerOrder> orders) {
    }
}
