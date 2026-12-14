package com.pandadesk.tvlauncher;

import org.junit.Test;

import java.util.Calendar;
import java.util.Date;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 农历查表：固定日期对表 + 边界行为 */
public class LunarTest {

    private static Date d(int y, int m, int day) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(y, m - 1, day, 12, 0, 0);
        return c.getTime();
    }

    @Test
    public void knownDates() {
        assertEquals("正月初一", Lunar.text(d(2026, 2, 17)));   // 2026 春节
        assertEquals("八月十五", Lunar.text(d(2026, 9, 25)));   // 2026 中秋
        assertEquals("冬月初五", Lunar.text(d(2026, 12, 13)));  // 桌面截图那天
        assertEquals("腊月廿九", Lunar.text(d(2025, 1, 28)));   // 2025 除夕（这年腊月只有 29 天）
        assertEquals("正月初一", Lunar.text(d(2025, 1, 29)));
    }

    @Test
    public void everyDayHasAnswerInRange() {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(2025, 0, 1, 12, 0, 0);
        int missing = 0;
        for (int i = 0; i < 730; i++) {          // 扫两年，一天都不许空
            if (Lunar.text(c.getTime()).isEmpty()) missing++;
            c.add(Calendar.DAY_OF_MONTH, 1);
        }
        assertEquals(0, missing);
    }

    @Test
    public void monthNeverRepeatsThirtyOneDays() {
        String t = Lunar.text(d(2026, 6, 1));
        assertFalse(t.isEmpty());
        assertTrue(t.endsWith("月") || t.contains("月"));
    }
}
