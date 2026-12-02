package com.depositcock.reply;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import com.depositcock.band.BandApi;
import com.depositcock.band.BandApiException;
import com.depositcock.common.AppProperties;
import com.depositcock.groupbuy.GroupBuy;
import com.depositcock.groupbuy.GroupBuyRepository;
import com.depositcock.settings.Settings;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 줄 세운 확인 댓글을 하나씩 밴드에 단다 (13-5-4). 밴드 API 호출 간격은 BandCallGate 가 지킨다.
 * 댓글 작성 API 는 어느 댓글에 답하는지 지정할 수 없어 글 아래 새 댓글로 달린다 (8-3).
 */
@Component
@Slf4j
public class ReplySender {

    private final ReplyDraftRepository repository;
    private final GroupBuyRepository groupBuyRepository;
    private final BandApi bandApi;
    private final Settings settings;
    private final AppProperties properties;
    private final Clock clock;
    private final TransactionTemplate tx;

    public ReplySender(ReplyDraftRepository repository, GroupBuyRepository groupBuyRepository, BandApi bandApi,
                       Settings settings, AppProperties properties, Clock clock, PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.groupBuyRepository = groupBuyRepository;
        this.bandApi = bandApi;
        this.settings = settings;
        this.properties = properties;
        this.clock = clock;
        this.tx = new TransactionTemplate(transactionManager);
    }

    private record Job(Long replyId, String bandKey, String postKey, String body) {
    }

    @Scheduled(fixedDelay = 3_000, initialDelay = 3_000)
    public void tick() {
        if (properties.schedulerEnabled()) {
            sendQueued(50);
        }
    }

    /** 줄에 선 것을 최대 limit 개 보낸다. 보낸 수를 돌려준다 (테스트도 부름) */
    public int sendQueued(int limit) {
        int sent = 0;
        for (int i = 0; i < limit; i++) {
            Optional<String> token = settings.bandToken();
            Job job = tx.execute(status -> repository.findFirstByStatusOrderByQueuedAtAscIdAsc(ReplyStatus.QUEUED)
                    .map(d -> {
                        GroupBuy g = groupBuyRepository.findById(d.getGroupBuyId()).orElseThrow();
                        return new Job(d.getId(), g.getBandKey(), g.getPostKey(), d.getBody());
                    }).orElse(null));
            if (job == null) {
                return sent;
            }
            if (token.isEmpty()) {
                finish(job.replyId(), "밴드 연결이 필요합니다. [설정]에서 밴드 토큰을 넣어 주세요.");
                continue;
            }
            try {
                bandApi.createComment(token.get(), job.bandKey(), job.postKey(), job.body());
                finish(job.replyId(), null);
                sent++;
            } catch (BandApiException e) {
                finish(job.replyId(), e.getMessage());
                if (e.isTokenProblem()) {
                    return sent;
                }
            } catch (RuntimeException e) {
                log.warn("확인 댓글을 보내지 못했습니다", e);
                finish(job.replyId(), "보내지 못했습니다. 잠시 뒤 다시 보내 주세요.");
            }
        }
        return sent;
    }

    private void finish(Long replyId, String error) {
        tx.executeWithoutResult(status -> repository.findById(replyId).ifPresent(d -> {
            if (d.getStatus() != ReplyStatus.QUEUED) {
                return; // 그 사이 판매자가 멈춤
            }
            LocalDateTime now = LocalDateTime.now(clock);
            if (error == null) {
                d.sent(now);
            } else {
                d.failed(error, now);
            }
        }));
    }
}
