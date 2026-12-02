package com.depositcock.reply;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.depositcock.band.BandApi;
import com.depositcock.common.ApiException;
import com.depositcock.common.ErrorCode;
import com.depositcock.groupbuy.GroupBuy;
import com.depositcock.groupbuy.GroupBuyRepository;
import com.depositcock.order.CustomerOrder;
import com.depositcock.order.CustomerOrderRepository;
import com.depositcock.reply.ReplyDtos.RepliesResponse;
import com.depositcock.reply.ReplyDtos.ReplyView;
import com.depositcock.settings.Settings;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 확인 댓글 화면: 목록, 문구 고치기, 보내기(줄 세우기), 건너뛰기, 밴드에서 지우기 (13-5-4) */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ReplyService {

    private static final Set<ReplyStatus> PENDING = Set.of(ReplyStatus.DRAFT, ReplyStatus.FAILED);

    private final ReplyDraftRepository repository;
    private final GroupBuyRepository groupBuyRepository;
    private final CustomerOrderRepository orderRepository;
    private final BandApi bandApi;
    private final Settings settings;
    private final Clock clock;

    public RepliesResponse list(Long groupBuyId) {
        GroupBuy g = groupBuy(groupBuyId);
        Map<Long, Integer> orderNos = orderRepository.findByGroupBuyIdOrderByOrderNoAsc(g.getId()).stream()
                .collect(Collectors.toMap(CustomerOrder::getCustomerId, CustomerOrder::getOrderNo, (a, b) -> a));
        List<ReplyDraft> all = repository.findByGroupBuyIdOrderByIdAsc(g.getId());
        Function<ReplyDraft, ReplyView> view = d -> view(d, orderNos.get(d.getCustomer().getId()));
        return new RepliesResponse(
                all.stream().filter(d -> d.getStatus().isPending()).map(view).toList(),
                all.stream().filter(d -> d.getStatus() == ReplyStatus.QUEUED)
                        .sorted(Comparator.comparing(ReplyDraft::getQueuedAt, Comparator.nullsLast(Comparator.naturalOrder())))
                        .map(view).toList(),
                all.stream().filter(d -> d.getStatus() == ReplyStatus.SENT || d.getStatus() == ReplyStatus.SKIPPED)
                        .sorted(Comparator.comparing(ReplyDraft::getUpdatedAt).reversed()).limit(300).map(view).toList(),
                settings.bandToken().isPresent());
    }

    @Transactional
    public void edit(Long groupBuyId, Long replyId, String body) {
        ReplyDraft draft = draft(groupBuyId, replyId);
        if (!draft.getStatus().isPending()) {
            throw new ApiException(ErrorCode.REPLY_NOT_EDITABLE);
        }
        draft.edit(body, LocalDateTime.now(clock));
    }

    /** [보내기]: 줄에 세운다. 실제로 다는 것은 ReplySender (밴드 API 호출 간격을 지켜 하나씩) */
    @Transactional
    public int send(Long groupBuyId, List<Long> ids) {
        GroupBuy g = groupBuy(groupBuyId);
        if (settings.bandToken().isEmpty()) {
            throw new ApiException(ErrorCode.BAND_TOKEN_REQUIRED);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        List<ReplyDraft> drafts = repository.findByGroupBuyIdAndIdIn(g.getId(), ids).stream()
                .filter(d -> d.getStatus().isPending())
                .sorted(Comparator.comparing(ReplyDraft::getId))
                .toList();
        drafts.forEach(d -> d.queue(now));
        return drafts.size();
    }

    @Transactional
    public int sendAll(Long groupBuyId) {
        GroupBuy g = groupBuy(groupBuyId);
        List<Long> ids = repository.findByGroupBuyIdOrderByIdAsc(g.getId()).stream()
                .filter(d -> d.getStatus() == ReplyStatus.DRAFT).map(ReplyDraft::getId).toList();
        return ids.isEmpty() ? 0 : send(groupBuyId, ids);
    }

    @Transactional
    public void skip(Long groupBuyId, Long replyId) {
        ReplyDraft draft = draft(groupBuyId, replyId);
        if (!draft.getStatus().isPending()) {
            throw new ApiException(ErrorCode.REPLY_NOT_EDITABLE);
        }
        draft.skip(LocalDateTime.now(clock));
    }

    @Transactional
    public int skipAll(Long groupBuyId) {
        GroupBuy g = groupBuy(groupBuyId);
        LocalDateTime now = LocalDateTime.now(clock);
        List<ReplyDraft> pending = repository.findByGroupBuyIdOrderByIdAsc(g.getId()).stream()
                .filter(d -> d.getStatus().isPending()).toList();
        pending.forEach(d -> d.skip(now));
        return pending.size();
    }

    /** 보내는 중인 것을 멈춤 (아직 안 보낸 것은 다시 "보내기 전"으로) */
    @Transactional
    public int cancelQueued(Long groupBuyId) {
        GroupBuy g = groupBuy(groupBuyId);
        LocalDateTime now = LocalDateTime.now(clock);
        List<ReplyDraft> queued = repository.findByGroupBuyIdOrderByIdAsc(g.getId()).stream()
                .filter(d -> d.getStatus() == ReplyStatus.QUEUED).toList();
        queued.forEach(d -> d.regenerate(d.getBody(), d.getContentKey(), now));
        return queued.size();
    }

    /**
     * [밴드에서 지우기]: 보낸 확인 댓글을 밴드에서 지운다 (같은 Client ID 로 단 댓글만 지울 수 있음, 8-9).
     * 밴드 호출을 기다리는 동안 트랜잭션이 열려 있지만, 판매자 PC 한 대에서 혼자 쓰는 DB 라 괜찮다
     */
    @Transactional
    public void removeFromBand(Long groupBuyId, Long replyId) {
        GroupBuy g = groupBuy(groupBuyId);
        ReplyDraft draft = draft(groupBuyId, replyId);
        if (draft.getStatus() != ReplyStatus.SENT) {
            throw new ApiException(ErrorCode.REPLY_NOT_SENT);
        }
        if (draft.getRemovedAt() != null) {
            throw new ApiException(ErrorCode.REPLY_ALREADY_REMOVED);
        }
        if (draft.getBandCommentKey() == null) {
            throw new ApiException(ErrorCode.REPLY_COMMENT_NOT_FOUND);
        }
        String token = settings.bandToken().orElseThrow(() -> new ApiException(ErrorCode.BAND_TOKEN_REQUIRED));
        bandApi.removeComment(token, g.getBandKey(), g.getPostKey(), draft.getBandCommentKey());
        draft.markRemoved(LocalDateTime.now(clock));
    }

    /** 공구별 보낼 확인 댓글 수 (공구 목록) */
    public Map<Long, Long> pendingCounts() {
        return repository.countByGroupBuy(PENDING).stream()
                .collect(Collectors.toMap(r -> (Long) r[0], r -> ((Number) r[1]).longValue()));
    }

    public long pendingCount(Long groupBuyId) {
        return repository.countByGroupBuyIdAndStatusIn(groupBuyId, PENDING);
    }

    private ReplyDraft draft(Long groupBuyId, Long replyId) {
        return repository.findByIdAndGroupBuyId(replyId, groupBuyId)
                .orElseThrow(() -> new ApiException(ErrorCode.REPLY_NOT_FOUND));
    }

    private GroupBuy groupBuy(Long id) {
        return groupBuyRepository.findById(id).orElseThrow(() -> new ApiException(ErrorCode.GROUP_BUY_NOT_FOUND));
    }

    private static ReplyView view(ReplyDraft d, Integer orderNo) {
        return new ReplyView(d.getId(), d.getKind(), d.getKind().getLabel(), d.getStatus(), d.getStatus().getLabel(),
                d.getCustomer().getNickname(), orderNo, d.getBody(), d.isEdited(), d.getError(), d.getCreatedAt(),
                d.getQueuedAt(), d.getSentAt(), d.getStatus() == ReplyStatus.SENT && d.getBandCommentKey() != null
                        && d.getRemovedAt() == null, d.getRemovedAt());
    }
}
