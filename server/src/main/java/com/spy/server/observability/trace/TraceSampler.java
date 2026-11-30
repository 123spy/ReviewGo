package com.spy.server.observability.trace;

import com.spy.server.observability.config.ObservabilityProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TraceSampler {

    private static final int BUCKET_COUNT = 10_000;

    private final ObservabilityProperties properties;

    /**
     * 根据 traceId 做确定性采样。同一个 traceId 在 HTTP、MQ 生产者和消费者中会得到相同结果，
     * 从而保证保留的是完整链路，而不是随机保留链路中的单个步骤。
     */
    public boolean shouldSample(String traceId) {
        int percentage = successPercentage();
        if (percentage == 0) {
            return false;
        }
        if (percentage == 100) {
            return true;
        }

        long hash = 0xcbf29ce484222325L;
        for (int i = 0; i < traceId.length(); i++) {
            hash ^= traceId.charAt(i);
            hash *= 0x100000001b3L;
        }
        // 对连续或结构相似的 traceId 再做一次雪崩混合，避免采样桶偏斜。
        hash ^= hash >>> 33;
        hash *= 0xff51afd7ed558ccdL;
        hash ^= hash >>> 33;
        hash *= 0xc4ceb9fe1a85ec53L;
        hash ^= hash >>> 33;
        long bucket = Long.remainderUnsigned(hash, BUCKET_COUNT);
        return bucket < percentage * 100L;
    }

    public double successSampleWeight() {
        int percentage = successPercentage();
        return percentage <= 0 ? 1D : 100D / percentage;
    }

    private int successPercentage() {
        return Math.max(0, Math.min(
                properties.getSampling().getSuccessPercentage(), 100
        ));
    }
}
