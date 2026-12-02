package com.depositcock.groupbuy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.depositcock.common.BaseTimeEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 상품. 번호 = sortOrder (1, 2, 3 …). 자동 인식 문구는 ProductKeyword (13-5-1) */
@Entity
@Table(name = "product")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_buy_id")
    private GroupBuy groupBuy;

    @Setter
    @Column(nullable = false)
    private String name;

    /** 용량 원문 (예: 1.5KG). 없으면 null */
    @Setter
    private String sizeText;

    @Setter
    @Column(nullable = false)
    private int unitPrice;

    /** 준비 수량. 넘어도 막지 않고 화면에 초과로 보인다. null 이면 제한 없음 */
    @Setter
    private Integer stockLimit;

    @Setter
    @Column(nullable = false)
    private int sortOrder;

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ProductKeyword> keywords = new ArrayList<>();

    public Product(GroupBuy groupBuy, String name, String sizeText, int unitPrice, Integer stockLimit, int sortOrder) {
        this.groupBuy = groupBuy;
        this.name = name;
        this.sizeText = sizeText;
        this.unitPrice = unitPrice;
        this.stockLimit = stockLimit;
        this.sortOrder = sortOrder;
    }

    /** 화면·주문 기록에 쓰는 이름: "양념게장 1.5KG" */
    public String displayName() {
        return sizeText == null || sizeText.isBlank() ? name : name + " " + sizeText;
    }

    public List<String> keywordList() {
        return keywords.stream().sorted(Comparator.comparingInt(ProductKeyword::getSortOrder)).map(ProductKeyword::getKeyword)
                .toList();
    }

    /** 문구를 통째로 바꾼다 (같은 문구는 하나만, 빈 문구는 뺌) */
    public void replaceKeywords(List<String> values) {
        keywords.clear();
        int order = 0;
        List<String> seen = new ArrayList<>();
        for (String value : values) {
            String keyword = value == null ? "" : value.trim();
            String key = keyword.replaceAll("\\s+", "").toLowerCase(java.util.Locale.ROOT);
            if (keyword.isEmpty() || seen.contains(key)) {
                continue;
            }
            seen.add(key);
            keywords.add(new ProductKeyword(this, keyword, ++order));
        }
    }
}
