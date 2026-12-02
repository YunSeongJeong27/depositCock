package com.depositcock.groupbuy;

import com.depositcock.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/** 상품의 자동 인식 문구 하나 (2026-12-02 Q2: 판매자가 추가·삭제) */
@Entity
@Table(name = "product_keyword")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductKeyword extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(nullable = false)
    private String keyword;

    @Column(nullable = false)
    private int sortOrder;

    ProductKeyword(Product product, String keyword, int sortOrder) {
        this.product = product;
        this.keyword = keyword;
        this.sortOrder = sortOrder;
    }
}
