package com.spy.server.mq.service;

import com.spy.server.common.ErrorCode;
import com.spy.server.exception.BusinessException;
import com.spy.server.mq.config.CouponOrderMqConfig;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

@Component
public class CouponOrderRetryPolicy {

    public boolean canRetry(int currentRetryCount) {
        return currentRetryCount >= 0
                && currentRetryCount < CouponOrderMqConfig.MAX_RETRY_COUNT;
    }

    /**
     * 参数、权限、数据不存在等确定性业务错误不会因等待而恢复，直接进入死信队列。
     * 系统、外部接口、数据库连接等异常保留为可重试，并由最大重试次数兜底。
     */
    public boolean isRetryable(Throwable throwable) {
        BusinessException businessException = findCause(throwable, BusinessException.class);
        if (businessException != null) {
            int code = businessException.getCode();
            return code == ErrorCode.SYSTEM_ERROR.getCode()
                    || code == ErrorCode.OPERATION_ERROR.getCode()
                    || code == ErrorCode.API_REQUEST_ERROR.getCode();
        }
        return findCause(throwable, IllegalArgumentException.class) == null
                && findCause(throwable, DataIntegrityViolationException.class) == null;
    }

    private <T extends Throwable> T findCause(Throwable throwable, Class<T> type) {
        Throwable current = throwable;
        while (current != null) {
            if (type.isInstance(current)) {
                return type.cast(current);
            }
            current = current.getCause();
        }
        return null;
    }
}
