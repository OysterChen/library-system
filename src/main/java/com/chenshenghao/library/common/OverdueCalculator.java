package com.chenshenghao.library.common;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

/**
 * 逾期计算。
 *
 * 抽成纯函数的原因：这是最容易出边界 bug 的一段逻辑（正好到期算不算逾期？
 * 逾期 1 小时算 0 天还是 1 天？），放在这里可以脱离数据库和 Spring 直接单测。
 */
public final class OverdueCalculator {

    private OverdueCalculator() {
    }

    /**
     * @param dueTime          应还时间
     * @param actualReturnTime 实际归还时间；未归还传 null，按"此刻"计算
     * @param now              当前时间（显式传入，方便单测构造任意时刻）
     */
    public static OverdueResult calc(LocalDateTime dueTime, LocalDateTime actualReturnTime, LocalDateTime now) {
        if (dueTime == null) {
            return new OverdueResult(false, 0, 0);
        }
        LocalDateTime reference = actualReturnTime != null ? actualReturnTime : now;

        // 正好到期不算逾期：只有严格晚于应还时间才算
        if (!reference.isAfter(dueTime)) {
            long remaining = Math.max(0, java.time.temporal.ChronoUnit.DAYS.between(reference, dueTime));
            return new OverdueResult(false, 0, remaining);
        }

        // 逾期不足一天按一天计，这是图书馆的通行计费规则
        long minutes = Duration.between(dueTime, reference).toMinutes();
        long days = (long) Math.ceil(minutes / (double) TimeUnit.DAYS.toMinutes(1));

        return new OverdueResult(true, Math.max(days, 1), 0);
    }

    /**
     * @param overdue       是否逾期
     * @param overdueDays   逾期天数（未逾期为 0）
     * @param remainingDays 剩余天数（已逾期为 0）
     */
    public record OverdueResult(boolean overdue, long overdueDays, long remainingDays) {
    }
}
