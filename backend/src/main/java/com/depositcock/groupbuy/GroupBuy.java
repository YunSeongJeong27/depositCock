package com.depositcock.groupbuy;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import com.depositcock.common.BaseTimeEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;

/** 공구 = 판매자가 밴드에 올린 공구 글 하나 (band_key + post_key) */
@Entity
@DynamicUpdate
@Table(name = "group_buy")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GroupBuy extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Setter
    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String bandKey;

    @Setter
    private String bandName;

    @Column(nullable = false)
    private String postKey;

    @Setter
    private String postSummary;

    @Setter
    private LocalDateTime postCreatedAt;

    /** 이 밴드에서 판매자 본인 (사용자 정보 조회 band_key 넣어서, 8-7). 판매자 댓글을 집계에서 뺀다 */
    @Setter
    private String sellerUserKey;
    @Setter
    private String sellerName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GroupBuyStatus status;

    @Setter
    private LocalDateTime closeAt;

    /** "1번 2개"처럼 상품 번호로 인식할지 (13-5-1) */
    @Setter
    @Column(nullable = false)
    private boolean numberKeywords;

    @Setter
    private String bankName;
    @Setter
    private String accountNumber;
    @Setter
    private String accountHolder;

    /** 집계에서 뺄 관리자 닉네임 (쉼표 구분) */
    @Setter
    private String adminNames;

    @Column(nullable = false)
    @Getter(AccessLevel.NONE)
    private int lastOrderNo;

    private LocalDateTime lastSyncedAt;
    private LocalDateTime lastSyncTriedAt;
    private String syncError;
    private LocalDateTime commentsPurgedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Setter
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "groupBuy", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Product> products = new ArrayList<>();

    public GroupBuy(String bandKey, String postKey, LocalDateTime now) {
        this.bandKey = bandKey;
        this.postKey = postKey;
        this.status = GroupBuyStatus.OPEN;
        this.numberKeywords = true;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void changeStatus(GroupBuyStatus status, LocalDateTime now) {
        this.status = status;
        this.updatedAt = now;
    }

    /** 다음 주문번호. 공구를 잠근 상태에서 부른다 */
    public int nextOrderNo() {
        return ++lastOrderNo;
    }

    public boolean isOpen() {
        return status == GroupBuyStatus.OPEN;
    }

    /** 자동 가져오기 대상인지: 열려 있고 댓글 원문을 지우지 않음 */
    public boolean isSyncable() {
        return isOpen() && commentsPurgedAt == null;
    }

    public void syncSucceeded(LocalDateTime now) {
        this.lastSyncedAt = now;
        this.lastSyncTriedAt = now;
        this.syncError = null;
    }

    public void syncFailed(String message, LocalDateTime now) {
        this.lastSyncTriedAt = now;
        this.syncError = message == null ? null : (message.length() > 1000 ? message.substring(0, 1000) : message);
    }

    public void markSyncTried(LocalDateTime now) {
        this.lastSyncTriedAt = now;
    }

    public void markCommentsPurged(LocalDateTime now) {
        this.commentsPurgedAt = now;
        this.updatedAt = now;
    }

    public List<String> adminNameList() {
        if (adminNames == null || adminNames.isBlank()) {
            return List.of();
        }
        return Arrays.stream(adminNames.split(",")).map(String::trim).filter(n -> !n.isEmpty()).toList();
    }

    public List<Product> sortedProducts() {
        return products.stream().sorted(Comparator.comparingInt(Product::getSortOrder).thenComparing(Product::getId,
                Comparator.nullsLast(Comparator.naturalOrder()))).toList();
    }

    /** 확인 댓글 {계좌} 자리: "토스뱅크 1000-0000-0000 홍길동" (없으면 빈칸) */
    public String accountText() {
        return String.join(" ", java.util.stream.Stream.of(bankName, accountNumber, accountHolder)
                .filter(v -> v != null && !v.isBlank()).toList());
    }
}
