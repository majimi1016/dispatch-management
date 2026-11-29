package com.example.dispatch;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;

// 「2026-11」の形の文字を年月にする(いくつもの画面で使うので1か所にまとめた)
public final class YearMonthParser {

    private YearMonthParser() {
    }

    // 空や変な形なら今月を返す
    public static YearMonth parseOrThisMonth(String ym) {
        if (ym == null || ym.isBlank()) {
            return YearMonth.now();
        }
        try {
            return YearMonth.parse(ym);
        } catch (DateTimeParseException e) {
            return YearMonth.now();
        }
    }
}
