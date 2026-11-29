package com.example.dispatch;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;

// 営業日数の自動計算(平日1日・土曜0.5日・日曜0日)のテスト
// 2026年11月:1日が日曜。日曜5回、土曜4回、平日21日 → 21 + 4×0.5 = 23日
class BusinessCalendarTest {

    private static final YearMonth NOV_2026 = YearMonth.of(2026, 11);

    @Test
    void 平日は1日_土曜は0点5日_日曜は0日() {
        assertDecimal("1", BusinessCalendar.weightOf(LocalDate.of(2026, 11, 2)));   // 月曜
        assertDecimal("0.5", BusinessCalendar.weightOf(LocalDate.of(2026, 11, 7))); // 土曜
        assertDecimal("0", BusinessCalendar.weightOf(LocalDate.of(2026, 11, 8)));   // 日曜
    }

    @Test
    void 月の営業日数() {
        assertDecimal("23", BusinessCalendar.daysOfMonth(NOV_2026));
        assertDecimal("25", BusinessCalendar.daysOfMonth(YearMonth.of(2026, 12)));
    }

    @Test
    void 指定した日までの営業日数_その日も含める() {
        assertDecimal("0", BusinessCalendar.daysUntil(NOV_2026, LocalDate.of(2026, 11, 1)));   // 1日(日)だけ
        assertDecimal("5.5", BusinessCalendar.daysUntil(NOV_2026, LocalDate.of(2026, 11, 7))); // 平日5日+土曜
        assertDecimal("11", BusinessCalendar.daysUntil(NOV_2026, LocalDate.of(2026, 11, 15)));
    }

    // 「23」と「23.0」を同じとみなして比べる
    static void assertDecimal(String expected, BigDecimal actual) {
        assertEquals(new BigDecimal(expected).stripTrailingZeros().toPlainString(),
                actual == null ? null : actual.stripTrailingZeros().toPlainString());
    }
}
