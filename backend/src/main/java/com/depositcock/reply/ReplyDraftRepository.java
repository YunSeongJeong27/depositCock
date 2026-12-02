package com.depositcock.reply;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ReplyDraftRepository extends JpaRepository<ReplyDraft, Long> {

    List<ReplyDraft> findByGroupBuyIdOrderByIdAsc(Long groupBuyId);

    Optional<ReplyDraft> findByIdAndGroupBuyId(Long id, Long groupBuyId);

    List<ReplyDraft> findByGroupBuyIdAndIdIn(Long groupBuyId, Collection<Long> ids);

    /** 보낼 차례인 확인 댓글 (가장 먼저 [보내기]를 누른 것) */
    Optional<ReplyDraft> findFirstByStatusOrderByQueuedAtAscIdAsc(ReplyStatus status);

    long countByGroupBuyIdAndStatusIn(Long groupBuyId, Collection<ReplyStatus> statuses);

    @Query("select r.groupBuyId, count(r) from ReplyDraft r where r.status in :statuses group by r.groupBuyId")
    List<Object[]> countByGroupBuy(Collection<ReplyStatus> statuses);
}
