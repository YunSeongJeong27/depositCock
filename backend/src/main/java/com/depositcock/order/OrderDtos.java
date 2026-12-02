package com.depositcock.order;

import java.time.LocalDateTime;
import java.util.List;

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
public final class OrderDtos {

    public record ItemView(Long productId, String productName, int quantity, int unitPrice) {
    }

    public record PaymentRecord(String depositorName, int amount, boolean manual, LocalDateTime confirmedAt,
                                LocalDateTime cancelledAt) {
    }

    public record ChangeRecord(String summary, ChangeActor changedBy, LocalDateTime changedAt) {
    }

    /**
     * 판매자 화면의 주문 한 줄.
     *
     * @param bandName       밴드 이름 그대로 (닉네임 + 동·호수)
     * @param autoUpdatable  댓글이 바뀌면 자동으로 따라가는 주문인지 (CustomerOrder.isAutoUpdatable)
     * @param commentItems   지금 댓글 합계 (구매자의 댓글을 더한 값)
     * @param commentDiffers 주문과 댓글 합계가 다름 (자동으로 안 바꾸는 주문만 생김 → [댓글대로 맞추기])
     * @param reviewCount    판매자가 정해야 하는 이 구매자의 댓글 수
     */
    @Builder
    public record SellerOrder(
            Long id,
            int orderNo,
            Long customerId,
            String bandName,
            String nickname,
            String unitAddress,
            String depositorName,
            String memo,
            List<ItemView> items,
            int totalQuantity,
            int expectedAmount,
            DisplayStatus status,
            String statusLabel,
            boolean active,
            boolean finished,
            boolean manual,
            boolean autoUpdatable,
            boolean paid,
            LocalDateTime paidAt,
            String paidDepositorName,
            Integer paidAmount,
            boolean pickedUp,
            LocalDateTime pickedUpAt,
            boolean refundRequired,
            LocalDateTime refundedAt,
            LocalDateTime orderedAt,
            LocalDateTime amountSetAt,
            LocalDateTime updatedAt,
            LocalDateTime cancelledAt,
            ChangeActor cancelledBy,
            List<PaymentRecord> payments,
            List<ChangeRecord> changes,
            List<ItemView> commentItems,
            boolean commentDiffers,
            int reviewCount) {
    }

    public record ItemRequest(@NotNull(message = "PRODUCT_NOT_FOUND") Long productId,
                              @Min(value = 0, message = "QUANTITY_RANGE") @Max(value = 9999, message = "QUANTITY_RANGE") int quantity) {
    }

    /** 판매자가 주문을 직접 고침 → 이후 댓글로 자동으로 바꾸지 않는다 (manual) */
    public record EditRequest(@Valid @NotNull(message = "QUANTITY_REQUIRED_FOR_CHANGE")
                              List<@NotNull(message = "PRODUCT_NOT_FOUND") ItemRequest> items,
                              @Size(max = 100, message = "DEPOSITOR_NAME_TOO_LONG") String depositorName,
                              @Size(max = 200, message = "NICKNAME_TOO_LONG") String nickname,
                              @Size(max = 100, message = "UNIT_ADDRESS_TOO_LONG") String unitAddress,
                              @Size(max = 1000, message = "MEMO_TOO_LONG") String memo) {
    }

    public record PickedUpRequest(boolean pickedUp) {
    }

    public record ManualPaidRequest(
            @NotBlank(message = "DEPOSITOR_NAME_REQUIRED") @Size(max = 200, message = "DEPOSITOR_NAME_TOO_LONG") String depositorName,
            @NotNull(message = "AMOUNT_REQUIRED") @Min(value = 0, message = "AMOUNT_MIN") Integer amount) {
    }
}
