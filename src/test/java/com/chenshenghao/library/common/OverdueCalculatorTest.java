package com.chenshenghao.library.common;

import com.chenshenghao.library.common.OverdueCalculator.OverdueResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 逾期计算边界测试。
 * 这段逻辑的好处是纯函数，不用启动 Spring、不用连库，构造任意时刻就能测。
 */
class OverdueCalculatorTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 10, 0, 0);

    @Test
    @DisplayName("未到期：不逾期，返回剩余天数")
    void notOverdue() {
        OverdueResult r = OverdueCalculator.calc(NOW.plusDays(5), null, NOW);

        assertFalse(r.overdue());
        assertEquals(0, r.overdueDays());
        assertEquals(5, r.remainingDays());
    }

    @Test
    @DisplayName("正好到期那一刻：不算逾期")
    void exactlyDue() {
        OverdueResult r = OverdueCalculator.calc(NOW, null, NOW);

        assertFalse(r.overdue());
        assertEquals(0, r.overdueDays());
        assertEquals(0, r.remainingDays());
    }

    @Test
    @DisplayName("逾期 1 小时：不足一天按一天计")
    void overdueOneHour() {
        OverdueResult r = OverdueCalculator.calc(NOW.minusHours(1), null, NOW);

        assertTrue(r.overdue());
        assertEquals(1, r.overdueDays());
        assertEquals(0, r.remainingDays());
    }

    @Test
    @DisplayName("逾期整 2 天：算 2 天")
    void overdueExactlyTwoDays() {
        OverdueResult r = OverdueCalculator.calc(NOW.minusDays(2), null, NOW);

        assertTrue(r.overdue());
        assertEquals(2, r.overdueDays());
    }

    @Test
    @DisplayName("逾期 2 天 1 小时：向上取整为 3 天")
    void overdueTwoDaysOneHour() {
        OverdueResult r = OverdueCalculator.calc(NOW.minusDays(2).minusHours(1), null, NOW);

        assertTrue(r.overdue());
        assertEquals(3, r.overdueDays());
    }

    @Test
    @DisplayName("已归还且按时：不逾期")
    void returnedOnTime() {
        LocalDateTime returnTime = NOW.minusDays(3);
        OverdueResult r = OverdueCalculator.calc(NOW.minusDays(1), returnTime, NOW);

        assertFalse(r.overdue());
        assertEquals(0, r.overdueDays());
    }

    @Test
    @DisplayName("已归还但超期：按实际归还时间算逾期天数，不按当前时间算")
    void returnedLate() {
        // 应还 11-25，实际 11-28 归还，今天是 12-01
        LocalDateTime due = LocalDateTime.of(2026, 11, 25, 10, 0);
        LocalDateTime returnTime = LocalDateTime.of(2026, 11, 28, 10, 0);

        OverdueResult r = OverdueCalculator.calc(due, returnTime, NOW);

        assertTrue(r.overdue());
        assertEquals(3, r.overdueDays(), "应按归还时间算 3 天，而不是按今天算 6 天");
    }

    @Test
    @DisplayName("应还时间为空（历史脏数据）：不判定逾期，也不报错")
    void nullDueTime() {
        OverdueResult r = OverdueCalculator.calc(null, null, NOW);

        assertFalse(r.overdue());
        assertEquals(0, r.overdueDays());
        assertEquals(0, r.remainingDays());
    }
}
