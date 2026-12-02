package com.depositcock.commentorder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.depositcock.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 밴드에서 가져온 댓글 원문 (13-5-2·13-5-3). 공구를 지우거나 [댓글 원문 지우기]를 누르면 지운다 (2026-12-02 Q4).
 * manualItems: 판매자가 정한 해석. null = 없음, "" = 주문 아님, "상품id:수량,상품id:수량" = 그 주문
 */
@Entity
@Table(name = "band_comment")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BandComment extends BaseTimeEntity {

    public static final int MAX_CONTENT = 4000;
    public static final int MAX_NAME = 200;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long groupBuyId;

    @Column(nullable = false)
    private String commentKey;

    private String authorUserKey;

    @Column(nullable = false)
    private String authorName;

    @Column(nullable = false)
    private String content;

    @Column(nullable = false)
    private LocalDateTime commentedAt;

    @Column(nullable = false)
    private LocalDateTime firstSeenAt;

    private LocalDateTime removedAt;

    private String manualItems;

    private LocalDateTime manualSetAt;

    public BandComment(Long groupBuyId, String commentKey, String authorUserKey, String authorName, String content,
                       LocalDateTime commentedAt, LocalDateTime now) {
        this.groupBuyId = groupBuyId;
        this.commentKey = commentKey;
        this.firstSeenAt = now;
        refresh(authorUserKey, authorName, content, commentedAt);
    }

    /**
     * 다시 가져온 값으로 바꾼다. 구매자가 밴드에서 본문을 고쳤으면 판매자가 정한 해석을 지운다 (다시 해석, 13-5-2).
     *
     * @return 본문이 바뀌었는지
     */
    public boolean refresh(String authorUserKey, String authorName, String content, LocalDateTime commentedAt) {
        String newContent = cut(content == null ? "" : content, MAX_CONTENT);
        boolean changed = this.content != null && !this.content.equals(newContent);
        this.authorUserKey = authorUserKey;
        this.authorName = cut(authorName == null ? "" : authorName.trim(), MAX_NAME);
        this.content = newContent;
        if (commentedAt != null) {
            this.commentedAt = commentedAt;
        } else if (this.commentedAt == null) {
            this.commentedAt = firstSeenAt;
        }
        this.removedAt = null;
        if (changed) {
            this.manualItems = null;
            this.manualSetAt = null;
        }
        return changed;
    }

    public void markRemoved(LocalDateTime now) {
        if (removedAt == null) {
            this.removedAt = now;
        }
    }

    public boolean isRemoved() {
        return removedAt != null;
    }

    /** 판매자가 정함: items 가 비어 있으면 "주문 아님" */
    public void resolve(List<CommentItem> items, LocalDateTime now) {
        this.manualItems = String.join(",", items.stream().map(i -> i.productId() + ":" + i.quantity()).toList());
        this.manualSetAt = now;
    }

    public void clearResolution() {
        this.manualItems = null;
        this.manualSetAt = null;
    }

    public boolean hasResolution() {
        return manualItems != null;
    }

    /** 판매자가 정한 해석을 결과로 (null 이면 정하지 않음) */
    public CommentParse manualParse() {
        if (manualItems == null) {
            return null;
        }
        if (manualItems.isBlank()) {
            return CommentParse.notOrder("");
        }
        List<CommentItem> items = new ArrayList<>();
        for (String part : manualItems.split(",")) {
            String[] kv = part.split(":");
            if (kv.length == 2) {
                try {
                    items.add(new CommentItem(Long.parseLong(kv[0].trim()), Integer.parseInt(kv[1].trim())));
                } catch (NumberFormatException ignored) {
                    // 잘못 저장된 값은 건너뜀
                }
            }
        }
        return items.isEmpty() ? CommentParse.notOrder("") : CommentParse.order(items, "");
    }

    /** 구매자 구분 키: 밴드 user_key, 없으면 이름 (13-5-3) */
    public String customerKey() {
        return customerKey(authorUserKey, authorName);
    }

    public static String customerKey(String userKey, String name) {
        return userKey != null && !userKey.isBlank() ? "u:" + userKey : "n:" + (name == null ? "" : name.trim());
    }

    private static String cut(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
