package com.depositcock.groupbuy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GroupBuyRepository extends JpaRepository<GroupBuy, Long> {

    List<GroupBuy> findAllByOrderByIdDesc();

    Optional<GroupBuy> findByBandKeyAndPostKey(String bandKey, String postKey);

    /** 자동 가져오기 대상 (열려 있고 댓글 원문을 지우지 않은 공구) */
    @Query("select g from GroupBuy g where g.status = com.depositcock.groupbuy.GroupBuyStatus.OPEN"
            + " and g.commentsPurgedAt is null order by g.id")
    List<GroupBuy> findSyncable();

    /** 마감 시각이 지난 열린 공구 */
    @Query("select g from GroupBuy g where g.status = com.depositcock.groupbuy.GroupBuyStatus.OPEN"
            + " and g.closeAt is not null and g.closeAt <= :now")
    List<GroupBuy> findExpiredOpen(@Param("now") LocalDateTime now);

    /** 공구 행을 잠가 같은 공구의 댓글 반영·주문 변경·입금 확정을 한 줄로 세운다 (주문번호 겹침 방지 등) */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from GroupBuy g where g.id = :id")
    Optional<GroupBuy> findByIdForUpdate(@Param("id") Long id);
}
