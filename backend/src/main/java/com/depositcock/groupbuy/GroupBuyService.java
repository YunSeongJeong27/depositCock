package com.depositcock.groupbuy;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.depositcock.band.BandApi;
import com.depositcock.band.BandApiException;
import com.depositcock.band.BandModels.Profile;
import com.depositcock.band.BandText;
import com.depositcock.commentorder.BandCommentRepository;
import com.depositcock.commentorder.CommentSync;
import com.depositcock.commentorder.ProductSize;
import com.depositcock.common.ApiException;
import com.depositcock.common.ErrorCode;
import com.depositcock.common.Texts;
import com.depositcock.customer.Customers;
import com.depositcock.deposit.AliasBook;
import com.depositcock.deposit.DepositPools;
import com.depositcock.groupbuy.GroupBuyDtos.GroupBuyRequest;
import com.depositcock.groupbuy.GroupBuyDtos.ProductRequest;
import com.depositcock.order.CustomerOrder;
import com.depositcock.order.CustomerOrderRepository;
import com.depositcock.settings.SettingKey;
import com.depositcock.settings.Settings;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 공구 등록·수정·마감·삭제, 댓글 원문 지우기 (docs/v2/design.md 13-1·13-5) */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class GroupBuyService {

    private final GroupBuyRepository groupBuyRepository;
    private final CustomerOrderRepository orderRepository;
    private final BandCommentRepository commentRepository;
    private final CommentSync commentSync;
    private final EntityManager entityManager;
    private final AliasBook aliasBook;
    private final Customers customers;
    private final DepositPools depositPools;
    private final BandApi bandApi;
    private final Settings settings;
    private final Clock clock;

    public GroupBuy get(Long id) {
        return groupBuyRepository.findById(id).orElseThrow(() -> new ApiException(ErrorCode.GROUP_BUY_NOT_FOUND));
    }

    /** 공구 행을 잠근다: 같은 공구의 댓글 반영·주문 변경·입금 확정을 한 줄로 세운다 */
    @Transactional(propagation = Propagation.MANDATORY)
    public GroupBuy lock(Long id) {
        GroupBuy groupBuy = groupBuyRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ApiException(ErrorCode.GROUP_BUY_NOT_FOUND));
        entityManager.refresh(groupBuy);
        return groupBuy;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void lockById(Long id) {
        groupBuyRepository.findByIdForUpdate(id);
    }

    /**
     * 공구 등록: 밴드 글 하나 + 상품. 댓글은 등록 뒤 자동 가져오기가 바로 가져온다 (SyncScheduler).
     * 판매자 본인 user_key 는 그 밴드의 사용자 정보 조회로 받는다 (판매자 댓글을 집계에서 빼려고, 8-7)
     */
    @Transactional
    public GroupBuy create(GroupBuyRequest r) {
        String bandKey = Texts.blankToNull(r.bandKey());
        String postKey = Texts.blankToNull(r.postKey());
        if (bandKey == null) {
            throw new ApiException(ErrorCode.BAND_KEY_REQUIRED);
        }
        if (postKey == null) {
            throw new ApiException(ErrorCode.POST_KEY_REQUIRED);
        }
        groupBuyRepository.findByBandKeyAndPostKey(bandKey, postKey).ifPresent(g -> {
            throw new ApiException(ErrorCode.GROUP_BUY_POST_TAKEN, g.getTitle());
        });
        LocalDateTime now = LocalDateTime.now(clock);
        GroupBuy groupBuy = new GroupBuy(bandKey, postKey, now);
        groupBuy.setBandName(Texts.blankToNull(r.bandName()));
        groupBuy.setPostSummary(r.postSummary() == null ? null : BandText.summary(r.postSummary(), 1000));
        groupBuy.setPostCreatedAt(r.postCreatedAt());
        fillSeller(groupBuy);
        apply(groupBuy, r, now);
        if (groupBuy.getCloseAt() != null && !groupBuy.getCloseAt().isAfter(now)) {
            throw new ApiException(ErrorCode.CLOSE_AT_PASSED);
        }
        groupBuyRepository.saveAndFlush(groupBuy);
        return groupBuy;
    }

    /** 판매자 본인: 그 밴드의 프로필 (실패하면 설정에 저장한 기본 프로필) */
    private void fillSeller(GroupBuy groupBuy) {
        String token = settings.bandToken().orElseThrow(() -> new ApiException(ErrorCode.BAND_TOKEN_REQUIRED));
        try {
            Profile profile = bandApi.profile(token, groupBuy.getBandKey());
            groupBuy.setSellerUserKey(profile.userKey());
            groupBuy.setSellerName(profile.name());
        } catch (BandApiException e) {
            if (e.isTokenProblem()) {
                throw e;
            }
            log.info("밴드별 프로필을 받지 못해 기본 프로필을 씁니다: {}", e.getMessage());
            groupBuy.setSellerUserKey(settings.get(SettingKey.BAND_USER_KEY));
            groupBuy.setSellerName(settings.get(SettingKey.BAND_USER_NAME));
        }
    }

    /** 공구 수정. 상품·문구가 바뀌면 저장된 댓글로 바로 다시 집계한다 (밴드를 부르지 않음) */
    @Transactional
    public GroupBuy update(Long id, GroupBuyRequest r) {
        GroupBuy groupBuy = lock(id);
        LocalDateTime now = LocalDateTime.now(clock);
        String oldAccountKey = DepositPools.accountKey(groupBuy);
        apply(groupBuy, r, now);
        depositPools.afterAccountChange(groupBuy, oldAccountKey);
        groupBuyRepository.flush();
        commentSync.reapplyLocked(groupBuy, now);
        return groupBuy;
    }

    @Transactional
    public GroupBuy close(Long id) {
        GroupBuy groupBuy = lock(id);
        groupBuy.changeStatus(GroupBuyStatus.CLOSED, LocalDateTime.now(clock));
        return groupBuy;
    }

    @Transactional
    public GroupBuy open(Long id) {
        GroupBuy groupBuy = lock(id);
        LocalDateTime now = LocalDateTime.now(clock);
        if (groupBuy.getCommentsPurgedAt() != null) {
            throw new ApiException(ErrorCode.REOPEN_AFTER_PURGE);
        }
        if (groupBuy.getCloseAt() != null && !groupBuy.getCloseAt().isAfter(now)) {
            throw new ApiException(ErrorCode.CLOSE_AT_PASSED);
        }
        groupBuy.changeStatus(GroupBuyStatus.OPEN, now);
        return groupBuy;
    }

    /** 마감 시각이 지난 열린 공구를 마감한다 (자동 가져오기가 부름) */
    @Transactional
    public int closeExpired(LocalDateTime now) {
        List<GroupBuy> expired = groupBuyRepository.findExpiredOpen(now);
        expired.forEach(g -> g.changeStatus(GroupBuyStatus.CLOSED, now));
        return expired.size();
    }

    /**
     * 댓글 원문 지우기 (2026-12-02 Q4). 마감한 공구만. 집계된 주문·입금·수령 기록은 남고, 댓글은 더 가져오지 않는다
     */
    @Transactional
    public void purgeComments(Long id) {
        GroupBuy groupBuy = lock(id);
        if (groupBuy.isOpen()) {
            throw new ApiException(ErrorCode.PURGE_ONLY_CLOSED);
        }
        commentRepository.deleteByGroupBuy(groupBuy.getId());
        groupBuy = lock(id);
        groupBuy.markCommentsPurged(LocalDateTime.now(clock));
    }

    /**
     * 공구 삭제: 댓글 원문·주문·입금·확인 댓글을 함께 지운다 (DB 의 ON DELETE CASCADE).
     * 이 공구의 입금 확정이 만든·바꾼 입금자 별칭은 되돌리고, 다른 공구에 주문이 없는 구매자도 지운다 (v1 개인정보 파기 규칙)
     */
    @Transactional
    public void delete(Long id) {
        GroupBuy groupBuy = lock(id);
        List<CustomerOrder> orders = orderRepository.findByGroupBuyIdOrderByOrderNoAsc(groupBuy.getId());
        aliasBook.undoAll(orders);
        LocalDateTime now = LocalDateTime.now(clock);
        depositPools.beforeDelete(groupBuy, now);
        entityManager.flush();
        orders.forEach(entityManager::detach);
        groupBuyRepository.delete(groupBuy);
        entityManager.flush();
        customers.deleteWithoutOrders(now);
    }

    private void apply(GroupBuy groupBuy, GroupBuyRequest r, LocalDateTime now) {
        if (r.products().isEmpty()) {
            throw new ApiException(ErrorCode.PRODUCT_REQUIRED);
        }
        for (ProductRequest p : r.products()) {
            String size = Texts.blankToNull(p.sizeText());
            if (size != null && ProductSize.parse(size) == null) {
                throw new ApiException(ErrorCode.PRODUCT_SIZE_INVALID, p.name().trim());
            }
        }
        groupBuy.setTitle(r.title().trim());
        groupBuy.setCloseAt(r.closeAt());
        groupBuy.setNumberKeywords(r.numberKeywords());
        groupBuy.setBankName(Texts.blankToNull(r.bankName()));
        groupBuy.setAccountNumber(Texts.blankToNull(r.accountNumber()));
        groupBuy.setAccountHolder(Texts.blankToNull(r.accountHolder()));
        groupBuy.setAdminNames(Texts.blankToNull(r.adminNames()));
        groupBuy.setUpdatedAt(now);
        syncProducts(groupBuy, r.products());
    }

    /** 요청의 id 로 기존 상품을 찾아 고치고, 없는 것은 추가, 빠진 것은 삭제 (주문이 있으면 삭제 불가) */
    private void syncProducts(GroupBuy groupBuy, List<ProductRequest> requests) {
        Map<Long, Product> existing = new HashMap<>();
        groupBuy.getProducts().forEach(p -> existing.put(p.getId(), p));
        Set<Long> kept = new HashSet<>();
        int order = 0;
        for (ProductRequest r : requests) {
            order++;
            String size = Texts.blankToNull(r.sizeText());
            List<String> keywords = r.keywords() == null ? List.of() : r.keywords();
            if (r.id() != null && existing.containsKey(r.id())) {
                Product product = existing.get(r.id());
                product.setName(r.name().trim());
                product.setSizeText(size);
                product.setUnitPrice(r.unitPrice());
                product.setStockLimit(r.stockLimit());
                product.setSortOrder(order);
                product.replaceKeywords(keywords);
                kept.add(r.id());
            } else if (r.id() != null) {
                throw new ApiException(ErrorCode.PRODUCT_ID_NOT_FOUND, r.id());
            } else {
                Product product = new Product(groupBuy, r.name().trim(), size, r.unitPrice(), r.stockLimit(), order);
                product.replaceKeywords(keywords);
                groupBuy.getProducts().add(product);
            }
        }
        for (Product product : List.copyOf(groupBuy.getProducts())) {
            if (product.getId() != null && !kept.contains(product.getId())) {
                if (orderRepository.existsByItemsProductId(product.getId())) {
                    throw new ApiException(ErrorCode.PRODUCT_HAS_ORDERS, product.displayName());
                }
                groupBuy.getProducts().remove(product);
            }
        }
    }
}
