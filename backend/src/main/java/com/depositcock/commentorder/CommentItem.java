package com.depositcock.commentorder;

/** 댓글에서 읽은 상품 한 줄: 어떤 상품을 몇 개 */
public record CommentItem(Long productId, int quantity) {
}
