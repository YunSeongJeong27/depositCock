package com.depositcock.reply;

import java.time.LocalDateTime;

import com.depositcock.common.BaseTimeEntity;
import com.depositcock.customer.Customer;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 확인 댓글 하나 (13-5-4). 입금콕이 만들어 두고, 판매자가 [보내기]를 눌러야 밴드에 단다 (2026-11-30 사용자 결정).
 * contentKey: 무엇에 대한 확인인지 (주문 내용·금액, 입금 확정 id). 같은 내용으로 다시 만들지 않는다
 */
@Entity
@Table(name = "reply_draft")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReplyDraft extends BaseTimeEntity {

    public static final int MAX_BODY = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long groupBuyId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReplyKind kind;

    @Column(nullable = false)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReplyStatus status;

    @Column(nullable = false)
    private String contentKey;

    /** 판매자가 문구를 직접 고쳤는지 */
    @Column(nullable = false)
    private boolean edited;

    private String error;
    private LocalDateTime queuedAt;
    private LocalDateTime sentAt;
    private String bandCommentKey;
    private LocalDateTime removedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    ReplyDraft(Long groupBuyId, Customer customer, ReplyKind kind, String body, String contentKey, LocalDateTime now) {
        this.groupBuyId = groupBuyId;
        this.customer = customer;
        this.kind = kind;
        this.body = cut(body);
        this.contentKey = contentKey;
        this.status = ReplyStatus.DRAFT;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** 주문이 바뀌어 아직 안 보낸 초안의 문구를 다시 만든다 */
    void regenerate(String body, String contentKey, LocalDateTime now) {
        this.body = cut(body);
        this.contentKey = contentKey;
        this.status = ReplyStatus.DRAFT;
        this.error = null;
        this.updatedAt = now;
    }

    void edit(String body, LocalDateTime now) {
        this.body = cut(body);
        this.edited = true;
        this.updatedAt = now;
    }

    void queue(LocalDateTime now) {
        this.status = ReplyStatus.QUEUED;
        this.queuedAt = now;
        this.error = null;
        this.updatedAt = now;
    }

    void sent(LocalDateTime now) {
        this.status = ReplyStatus.SENT;
        this.sentAt = now;
        this.error = null;
        this.updatedAt = now;
    }

    void failed(String error, LocalDateTime now) {
        this.status = ReplyStatus.FAILED;
        this.error = error == null ? null : error.length() > 1000 ? error.substring(0, 1000) : error;
        this.updatedAt = now;
    }

    void skip(LocalDateTime now) {
        this.status = ReplyStatus.SKIPPED;
        this.updatedAt = now;
    }

    void linkBandComment(String commentKey) {
        this.bandCommentKey = commentKey;
    }

    void markRemoved(LocalDateTime now) {
        this.removedAt = now;
        this.updatedAt = now;
    }

    private static String cut(String body) {
        String value = body == null ? "" : body.trim();
        return value.length() <= MAX_BODY ? value : value.substring(0, MAX_BODY);
    }
}
