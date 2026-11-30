package com.spy.server.mq;

import com.spy.server.common.ErrorCode;
import com.spy.server.exception.BusinessException;
import com.spy.server.mq.config.CouponOrderMqConfig;
import com.spy.server.mq.service.CouponOrderRetryPolicy;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CouponOrderRetryPolicyTest {

    private final CouponOrderRetryPolicy policy = new CouponOrderRetryPolicy();

    @Test
    void shouldCalculateFiveRetryDelays() {
        assertThat(CouponOrderMqConfig.MAX_RETRY_COUNT).isEqualTo(5);
        assertThat(CouponOrderMqConfig.retryDelayMs(1)).isEqualTo(5_000);
        assertThat(CouponOrderMqConfig.retryDelayMs(2)).isEqualTo(10_000);
        assertThat(CouponOrderMqConfig.retryDelayMs(3)).isEqualTo(15_000);
        assertThat(CouponOrderMqConfig.retryDelayMs(4)).isEqualTo(20_000);
        assertThat(CouponOrderMqConfig.retryDelayMs(5)).isEqualTo(25_000);
        assertThat(CouponOrderMqConfig.retryQueueName(3)).isEqualTo("coupon.order.retry.queue.3");
        assertThat(CouponOrderMqConfig.retryRoutingKey(3)).isEqualTo("coupon.order.retry.changed.3");
    }

    @Test
    void shouldDeclareOneTtlQueueForEachRetryRound() {
        Declarables topology = new CouponOrderMqConfig().couponOrderRetryTopology();
        List<Queue> queues = topology.getDeclarables().stream()
                .filter(Queue.class::isInstance)
                .map(Queue.class::cast)
                .toList();

        assertThat(queues).hasSize(5);
        for (int retryRound = 1; retryRound <= CouponOrderMqConfig.MAX_RETRY_COUNT; retryRound++) {
            int round = retryRound;
            Queue queue = queues.stream()
                    .filter(item -> CouponOrderMqConfig.retryQueueName(round).equals(item.getName()))
                    .findFirst()
                    .orElseThrow();
            assertThat(((Number) queue.getArguments().get("x-message-ttl")).intValue())
                    .isEqualTo(CouponOrderMqConfig.retryDelayMs(round));
            assertThat(queue.getArguments().get("x-dead-letter-exchange"))
                    .isEqualTo(CouponOrderMqConfig.COUPON_ORDER_EXCHANGE);
        }
    }

    @Test
    void shouldRejectRetryRoundOutsideConfiguredRange() {
        assertThatThrownBy(() -> CouponOrderMqConfig.retryDelayMs(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CouponOrderMqConfig.retryDelayMs(6))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldNotRetryDeterministicBusinessOrFieldErrors() {
        assertThat(policy.isRetryable(new BusinessException(ErrorCode.PARAMS_ERROR, "couponId 非法")))
                .isFalse();
        assertThat(policy.isRetryable(new BusinessException(ErrorCode.NOT_FOUND_ERROR, "优惠券不存在")))
                .isFalse();
        assertThat(policy.isRetryable(new IllegalArgumentException("字段格式错误")))
                .isFalse();
        assertThat(policy.isRetryable(new DataIntegrityViolationException("唯一键冲突")))
                .isFalse();
    }

    @Test
    void shouldRetryTransientAndSystemErrors() {
        assertThat(policy.isRetryable(new RuntimeException("database connection timed out"))).isTrue();
        assertThat(policy.isRetryable(new BusinessException(ErrorCode.SYSTEM_ERROR, "网络波动"))).isTrue();
        assertThat(policy.isRetryable(new BusinessException(ErrorCode.OPERATION_ERROR, "保存暂时失败"))).isTrue();
    }

    @Test
    void shouldAllowExactlyFiveRetriesAfterInitialAttempt() {
        assertThat(policy.canRetry(0)).isTrue();
        assertThat(policy.canRetry(4)).isTrue();
        assertThat(policy.canRetry(5)).isFalse();
        assertThat(policy.canRetry(-1)).isFalse();
    }
}
