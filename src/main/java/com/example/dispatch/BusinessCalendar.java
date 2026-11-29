package com.example.dispatch;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;

// 営業日数の自動計算(平日=1日、土曜=0.5日、日曜=0日)
public class BusinessCalendar {

    private static final BigDecimal HALF = new BigDecimal("0.5");

    private BusinessCalendar() {
    }

    // 1日ぶんの重さ
    public static BigDecimal weightOf(LocalDate date) {
        DayOfWeek dayOfWeek = date.getDayOfWeek();
        if (dayOfWeek == DayOfWeek.SUNDAY) {
            return BigDecimal.ZERO;
        }
        if (dayOfWeek == DayOfWeek.SATURDAY) {
            return HALF;
        }
        return BigDecimal.ONE;
    }

    // その月の営業日数(自動)
    public static BigDecimal daysOfMonth(YearMonth ym) {
        return daysUntil(ym, ym.atEndOfMonth());
    }

    // その月の1日から until まで(until の日も含む)の営業日数(自動)
    public static BigDecimal daysUntil(YearMonth ym, LocalDate until) {
        BigDecimal total = BigDecimal.ZERO;
        for (int d = 1; d <= ym.lengthOfMonth(); d++) {
            LocalDate date = ym.atDay(d);
            if (date.isAfter(until)) {
                break;
            }
            total = total.add(weightOf(date));
        }
        return total;
    }
}
