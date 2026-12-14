package com.pandadesk.tvlauncher;

import org.junit.Test;

import java.util.Calendar;
import java.util.Date;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 天气代码映射 + 桌面日期/问候语格式 */
public class WeatherTest {

    @Test
    public void wmoCodeMapping() {
        assertEquals("晴", Weather.desc(0));
        assertEquals("多云", Weather.desc(2));
        assertEquals("雾", Weather.desc(45));
        assertEquals("雨", Weather.desc(63));
        assertEquals("雪", Weather.desc(73));
        assertEquals("阵雨", Weather.desc(81));
        assertEquals("雷雨", Weather.desc(96));
        assertEquals("多云", Weather.desc(999));   // 未知代码不能崩，落到默认
    }

    @Test
    public void greetingByHour() {
        assertEquals("夜深了", Weather.greeting(at(3)));
        assertEquals("早上好", Weather.greeting(at(7)));
        assertEquals("上午好", Weather.greeting(at(10)));
        assertEquals("中午好", Weather.greeting(at(13)));
        assertEquals("下午好", Weather.greeting(at(16)));
        assertEquals("晚上好", Weather.greeting(at(20)));
    }

    @Test
    public void dateLineCarriesLunar() {
        String line = Weather.dateLine(at(0));
        assertTrue(line.contains("月"));
        assertTrue(line.startsWith("12月14日"));
        assertTrue(line.contains("农历"));
    }

    @Test
    public void dateLineSurvivesOutOfRangeYears() {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(1990, 5, 1, 12, 0, 0);
        String line = Weather.dateLine(c.getTime());   // 农历表从 2023 起，老日期只显示公历
        assertTrue(line.startsWith("6月1日"));
        assertFalse(line.contains("农历"));
    }

    private static Date at(int hour) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(2026, 11, 14, hour, 0, 0);
        return c.getTime();
    }
}
