package com.depositcock.band;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import com.depositcock.settings.Settings;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 밴드 API 호출을 한 줄로 세우고 호출 사이에 최소 간격을 둔다 (13-5-5).
 * 근거: 밴드 JS 예제 문서 "짧은 간격의 호출은 거부됩니다. 10초 정도의 시간 간격을 유지하세요" (9장).
 * 공식 오류 표에 1003 "쿨타임 제한"이 있지만 간격 길이는 적혀 있지 않다 (8-5). 간격은 설정에서 바꾼다.
 * 자동 가져오기·확인 댓글 보내기·화면의 밴드 목록 조회가 모두 이 문을 지난다.
 */
@Component
public class BandCallGate {

    interface Sleeper {
        void sleep(long nanos) throws InterruptedException;
    }

    private final IntSupplier intervalSeconds;
    private final Sleeper sleeper;
    private final LongSupplier nanoTime;
    private final ReentrantLock lock = new ReentrantLock(true);
    private long lastCallNanos;
    private boolean called;

    @Autowired
    public BandCallGate(Settings settings) {
        this(settings::callIntervalSeconds, TimeUnit.NANOSECONDS::sleep, System::nanoTime);
    }

    BandCallGate(IntSupplier intervalSeconds, Sleeper sleeper, LongSupplier nanoTime) {
        this.intervalSeconds = intervalSeconds;
        this.sleeper = sleeper;
        this.nanoTime = nanoTime;
    }

    public <T> T call(Supplier<T> action) {
        lock.lock();
        try {
            if (called) {
                long wait = lastCallNanos + TimeUnit.SECONDS.toNanos(intervalSeconds.getAsInt()) - nanoTime.getAsLong();
                if (wait > 0) {
                    sleeper.sleep(wait);
                }
            }
            try {
                return action.get();
            } finally {
                called = true;
                lastCallNanos = nanoTime.getAsLong();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw BandApiException.of(BandApiException.UNREACHABLE, "interrupted");
        } finally {
            lock.unlock();
        }
    }

    /** 1003(쿨타임)을 받았을 때 한 번 더 쉬는 시간 */
    public void coolDown() {
        try {
            sleeper.sleep(TimeUnit.SECONDS.toNanos(Math.max(15, intervalSeconds.getAsInt() * 2L)));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
