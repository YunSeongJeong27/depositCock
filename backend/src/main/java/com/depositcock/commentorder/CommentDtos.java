package com.depositcock.commentorder;

import java.time.LocalDateTime;
import java.util.List;

import com.depositcock.order.OrderDtos.ItemRequest;
import com.depositcock.order.OrderDtos.ItemView;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class CommentDtos {

    /**
     * 댓글 화면 한 줄.
     *
     * @param content       태그를 지운 본문
     * @param excludedLabel 집계에서 뺀 이유 (판매자 본인·관리자·밴드에서 지워짐). 집계에 들어가면 null
     * @param items         ORDER: 읽은 상품·수량, REVIEW: 추정한 것
     * @param manual        판매자가 해석을 정한 댓글
     */
    public record CommentView(Long id, String authorName, String content, LocalDateTime commentedAt, String excludedLabel,
                              ParseType type, String typeLabel, List<ItemView> items, boolean cancelAll,
                              List<String> cancelProducts, String memo, String reviewReason, boolean manual,
                              Integer orderNo) {
    }

    public record ProductOption(Long id, int no, String displayName, int unitPrice) {
    }

    public record CommentsResponse(List<CommentView> comments, int reviewCount, List<ProductOption> products,
                                   LocalDateTime lastSyncedAt, String syncError, boolean purged) {
    }

    /** 판매자가 댓글 해석을 정함: notOrder 면 주문 아님, 아니면 items (수량 0 은 뺌) */
    public record ResolveRequest(@Valid List<ItemRequest> items, boolean notOrder) {
    }
}
