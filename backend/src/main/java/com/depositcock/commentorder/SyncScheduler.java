package com.depositcock.commentorder;

import java.time.Clock;
import java.time.LocalDateTime;

import com.depositcock.band.BandApiException;
import com.depositcock.common.ApiException;
import com.depositcock.common.AppProperties;
import com.depositcock.groupbuy.GroupBuyService;
import com.depositcock.settings.Settings;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 새 댓글 자동 가져오기 (2026-12-02 Q1: 기본 1분, 설정에서 바꿈). 5초마다 차례가 된 공구를 하나씩 가져온다.
 * 마감 시각이 지난 공구는 마감한다. 테스트에서는 끈다 (app.scheduler-enabled=false).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SyncScheduler {

    private final CommentSync commentSync;
    private final GroupBuyService groupBuyService;
    private final Settings settings;
    private final AppProperties properties;
    private final Clock clock;

    @Scheduled(fixedDelay = 5_000, initialDelay = 5_000)
    public void tick() {
        if (!properties.schedulerEnabled()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        try {
            groupBuyService.closeExpired(now);
        } catch (RuntimeException e) {
            log.warn("마감 시각이 지난 공구를 마감하지 못했습니다: {}", e.getMessage());
        }
        if (settings.bandToken().isEmpty()) {
            return;
        }
        for (Long id : commentSync.dueGroupBuyIds(now, settings.syncIntervalSeconds())) {
            try {
                commentSync.sync(id);
            } catch (BandApiException e) {
                log.info("공구 {} 댓글 자동 가져오기 실패: {}", id, e.getMessage());
                if (e.isTokenProblem()) {
                    return; // 토큰 문제면 다른 공구도 같은 결과라 이번 차례는 멈춘다
                }
            } catch (ApiException e) {
                log.info("공구 {} 댓글 자동 가져오기 건너뜀: {}", id, e.getMessage());
            } catch (RuntimeException e) {
                log.warn("공구 {} 댓글 자동 가져오기 오류", id, e);
            }
        }
    }
}
