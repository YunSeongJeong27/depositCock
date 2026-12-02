package com.depositcock.commentorder;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

import com.depositcock.band.BandApi;
import com.depositcock.band.BandApiException;
import com.depositcock.band.BandModels.Comment;
import com.depositcock.band.BandModels.Page;
import com.depositcock.common.ApiException;
import com.depositcock.common.ErrorCode;
import com.depositcock.groupbuy.GroupBuy;
import com.depositcock.groupbuy.GroupBuyRepository;
import com.depositcock.reply.ReplyDrafts;
import com.depositcock.settings.Settings;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 밴드에서 댓글을 가져와 저장하고 주문에 반영한다 (docs/v2/design.md 13-5-3).
 * - 밴드 API 호출(느림, 호출 간격 대기)은 DB 트랜잭션 밖에서 하고, 다 받은 뒤 공구 행을 잠그고 한 번에 반영한다
 * - 같은 공구를 동시에 두 번 가져오지 않는다 (자동 가져오기와 [지금 가져오기]가 겹칠 때)
 * - 목록을 끝까지 받았을 때만, 이번에 안 보인 댓글을 "밴드에서 지워짐"으로 본다
 */
@Service
@Slf4j
public class CommentSync {

    /** 한 공구의 댓글 페이지를 이만큼까지만 넘긴다 (밴드가 같은 페이지를 계속 줄 때 멈추게) */
    static final int MAX_PAGES = 300;

    private final GroupBuyRepository groupBuyRepository;
    private final BandCommentRepository commentRepository;
    private final CommentOrders commentOrders;
    private final ReplyDrafts replyDrafts;
    private final BandApi bandApi;
    private final Settings settings;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final Map<Long, ReentrantLock> running = new ConcurrentHashMap<>();

    public CommentSync(GroupBuyRepository groupBuyRepository, BandCommentRepository commentRepository,
                       CommentOrders commentOrders, ReplyDrafts replyDrafts, BandApi bandApi, Settings settings, Clock clock,
                       PlatformTransactionManager transactionManager) {
        this.groupBuyRepository = groupBuyRepository;
        this.commentRepository = commentRepository;
        this.commentOrders = commentOrders;
        this.replyDrafts = replyDrafts;
        this.bandApi = bandApi;
        this.settings = settings;
        this.clock = clock;
        this.tx = new TransactionTemplate(transactionManager);
    }

    /**
     * @param fetched         밴드에서 받은 댓글 수
     * @param newComments     처음 본 댓글 수
     * @param editedComments  본문이 바뀐 댓글 수
     * @param removedComments 밴드에서 사라진 댓글 수
     */
    public record SyncResult(int fetched, int newComments, int editedComments, int removedComments, int ordersCreated,
                             int ordersChanged, int ordersCancelled) {
    }

    private record Target(String bandKey, String postKey) {
    }

    private record Fetched(List<Comment> comments, boolean complete) {
    }

    /** 밴드에서 댓글을 가져와 반영한다 (자동 가져오기·[지금 가져오기]) */
    public SyncResult sync(Long groupBuyId) {
        ReentrantLock lock = running.computeIfAbsent(groupBuyId, id -> new ReentrantLock());
        if (!lock.tryLock()) {
            throw new ApiException(ErrorCode.SYNC_BUSY);
        }
        try {
            Target target = tx.execute(status -> {
                GroupBuy g = groupBuyRepository.findById(groupBuyId)
                        .orElseThrow(() -> new ApiException(ErrorCode.GROUP_BUY_NOT_FOUND));
                if (g.getCommentsPurgedAt() != null) {
                    throw new ApiException(ErrorCode.COMMENTS_PURGED);
                }
                if (!g.isOpen()) {
                    throw new ApiException(ErrorCode.GROUP_BUY_CLOSED);
                }
                return new Target(g.getBandKey(), g.getPostKey());
            });
            String token = settings.bandToken().orElseThrow(() -> new ApiException(ErrorCode.BAND_TOKEN_REQUIRED));
            Fetched fetched;
            try {
                fetched = fetchAll(token, target);
            } catch (BandApiException e) {
                recordFailure(groupBuyId, e.getMessage());
                throw e;
            }
            return tx.execute(status -> store(groupBuyId, fetched));
        } finally {
            lock.unlock();
        }
    }

    private Fetched fetchAll(String token, Target target) {
        List<Comment> all = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Map<String, String> next = null;
        for (int page = 0; page < MAX_PAGES; page++) {
            Page<Comment> result = bandApi.comments(token, target.bandKey(), target.postKey(), next);
            int added = 0;
            for (Comment c : result.items()) {
                if (c.commentKey() != null && seen.add(c.commentKey())) {
                    all.add(c);
                    added++;
                }
            }
            next = result.nextParams();
            if (next == null) {
                return new Fetched(all, true);
            }
            if (added == 0) {
                log.warn("밴드 댓글 다음 페이지에 새 댓글이 없어 멈춥니다 (공구 글 {})", target.postKey());
                return new Fetched(all, false);
            }
        }
        log.warn("밴드 댓글이 {}쪽을 넘어 멈춥니다 (공구 글 {})", MAX_PAGES, target.postKey());
        return new Fetched(all, false);
    }

    private SyncResult store(Long groupBuyId, Fetched fetched) {
        GroupBuy g = groupBuyRepository.findByIdForUpdate(groupBuyId)
                .orElseThrow(() -> new ApiException(ErrorCode.GROUP_BUY_NOT_FOUND));
        LocalDateTime now = LocalDateTime.now(clock);
        Map<String, BandComment> existing = new HashMap<>();
        commentRepository.findByGroupBuyIdOrderByCommentedAtAscIdAsc(g.getId()).forEach(c -> existing.put(c.getCommentKey(), c));
        Set<String> present = new HashSet<>();
        int created = 0;
        int edited = 0;
        for (Comment c : fetched.comments()) {
            present.add(c.commentKey());
            String userKey = c.author() == null ? null : c.author().userKey();
            String name = c.author() == null || c.author().name() == null ? "" : c.author().name();
            BandComment saved = existing.get(c.commentKey());
            if (saved == null) {
                commentRepository.save(new BandComment(g.getId(), c.commentKey(), userKey, name, c.content(),
                        c.createdAt() == null ? now : c.createdAt(), now));
                created++;
            } else if (saved.refresh(userKey, name, c.content(), c.createdAt())) {
                edited++;
            }
        }
        int removed = 0;
        if (fetched.complete()) {
            for (BandComment c : existing.values()) {
                if (!present.contains(c.getCommentKey()) && !c.isRemoved()) {
                    c.markRemoved(now);
                    removed++;
                }
            }
        }
        commentRepository.flush();
        CommentOrders.ApplyResult applied = reapplyLocked(g, now);
        g.syncSucceeded(now);
        return new SyncResult(fetched.comments().size(), created, edited, removed, applied.created(), applied.changed(),
                applied.cancelled());
    }

    /**
     * 저장된 댓글로 다시 집계해 주문·확인 댓글에 반영한다 (밴드를 부르지 않음).
     * 공구 행을 잠근 트랜잭션 안에서 부른다 (상품·문구 수정, 댓글 해석 정하기, 가져오기 뒤)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public CommentOrders.ApplyResult reapplyLocked(GroupBuy g, LocalDateTime now) {
        List<BandComment> comments = commentRepository.findByGroupBuyIdOrderByCommentedAtAscIdAsc(g.getId());
        CommentOrders.Analysis analysis = commentOrders.analyze(g, comments);
        CommentOrders.ApplyResult result = g.getCommentsPurgedAt() == null
                ? commentOrders.apply(g, analysis, now) : new CommentOrders.ApplyResult(0, 0, 0);
        replyDrafts.linkSent(g, comments.stream().filter(c -> CommentOrders.isSeller(g, c)).toList());
        replyDrafts.refresh(g, now);
        return result;
    }

    private void recordFailure(Long groupBuyId, String message) {
        try {
            tx.executeWithoutResult(status -> groupBuyRepository.findById(groupBuyId)
                    .ifPresent(g -> g.syncFailed(message, LocalDateTime.now(clock))));
        } catch (RuntimeException e) {
            log.warn("가져오기 실패를 기록하지 못했습니다: {}", e.getMessage());
        }
    }

    /** 자동 가져오기에서 쓴다: 지금 가져올 차례인 공구 (마지막 시도에서 주기만큼 지남) */
    public List<Long> dueGroupBuyIds(LocalDateTime now, int intervalSeconds) {
        return tx.execute(status -> groupBuyRepository.findSyncable().stream()
                .filter(g -> g.getLastSyncTriedAt() == null || !g.getLastSyncTriedAt().plusSeconds(intervalSeconds).isAfter(now))
                .map(GroupBuy::getId)
                .toList());
    }
}
