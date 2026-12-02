package com.depositcock.commentorder;

import java.util.List;

/**
 * 해석에 쓰는 상품 정보 (DB 와 떨어진 값). no = 상품 번호 (1, 2, 3 …)
 *
 * @param size     용량 (없거나 못 읽으면 null)
 * @param keywords 판매자가 정한 자동 인식 문구
 */
public record CatalogProduct(Long id, int no, String name, ProductSize size, List<String> keywords) {
}
