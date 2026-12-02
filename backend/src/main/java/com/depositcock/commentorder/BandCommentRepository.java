package com.depositcock.commentorder;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BandCommentRepository extends JpaRepository<BandComment, Long> {

    /** 시간순 (밴드 작성 시각, 같으면 가져온 순) */
    List<BandComment> findByGroupBuyIdOrderByCommentedAtAscIdAsc(Long groupBuyId);

    Optional<BandComment> findByIdAndGroupBuyId(Long id, Long groupBuyId);

    long countByGroupBuyId(Long groupBuyId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from BandComment c where c.groupBuyId = :groupBuyId")
    int deleteByGroupBuy(@Param("groupBuyId") Long groupBuyId);
}
