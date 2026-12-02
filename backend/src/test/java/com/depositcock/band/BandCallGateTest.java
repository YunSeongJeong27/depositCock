package com.depositcock.band;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BandCallGateTest {

    @Test
    void waitsBetweenCalls() {
        long[] now = {0};
        List<Long> slept = new ArrayList<>();
        BandCallGate gate = new BandCallGate(() -> 10, nanos -> {
            slept.add(nanos);
            now[0] += nanos;
        }, () -> now[0]);
        gate.call(() -> "first");
        now[0] += TimeUnit.SECONDS.toNanos(3);
        gate.call(() -> "second");
        assertThat(slept).containsExactly(TimeUnit.SECONDS.toNanos(7));
        now[0] += TimeUnit.SECONDS.toNanos(20);
        gate.call(() -> "third");
        assertThat(slept).hasSize(1);
    }
}
