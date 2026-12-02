package com.depositcock.reply;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ReplyDtos {

    /**
     * @param orderNo      이 구매자의 주문번호 (주문이 없으면 null)
     * @param canRemove    밴드에서 지울 수 있는지 (보낸 댓글을 찾았음)
     */
    public record ReplyView(Long id, ReplyKind kind, String kindLabel, ReplyStatus status, String statusLabel,
                            String customerName, Integer orderNo, String body, boolean edited, String error,
                            LocalDateTime createdAt, LocalDateTime queuedAt, LocalDateTime sentAt, boolean canRemove,
                            LocalDateTime removedAt) {
    }

    public record RepliesResponse(List<ReplyView> pending, List<ReplyView> sending, List<ReplyView> done,
                                  boolean bandConnected) {
    }

    public record EditRequest(@NotBlank(message = "REPLY_BODY_REQUIRED") @Size(max = 2000, message = "REPLY_BODY_TOO_LONG")
                              String body) {
    }

    public record IdsRequest(@NotEmpty(message = "REPLY_NOTHING_SELECTED")
                             List<@NotNull(message = "REPLY_NOTHING_SELECTED") Long> ids) {
    }
}
