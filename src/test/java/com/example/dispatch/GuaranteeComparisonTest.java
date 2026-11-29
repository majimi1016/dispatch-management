package com.example.dispatch;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static com.example.dispatch.BusinessCalendarTest.assertDecimal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// 保証との比較の計算(過不足・1日の目標・ここまでの目標・残り1日あたり)のテスト
class GuaranteeComparisonTest {

    // 営業日数と今日までの営業日数を決めて、1行だけの比較を作る
    private GuaranteeComparison.Row row(String totalDays, String elapsedDays, int guaranteed, long actual) {
        GuaranteeComparison comparison =
                new GuaranteeComparison(new BigDecimal(totalDays), new BigDecimal(elapsedDays));
        Company company = new Company();
        company.setName("B運送");
        company.setType(CompanyType.EXTERNAL);
        comparison.addRow(company, VehicleSize.TEN_TON, guaranteed, actual);
        return comparison.getRows().get(0);
    }

    @Test
    void 足りないとき_過不足はマイナスで_遅れになる() {
        // 営業日数20日のうち10日が過ぎた。補償100台に対して実績40台
        GuaranteeComparison.Row r = row("20", "10", 100, 40);

        assertEquals(-60L, r.getDiff());
        assertDecimal("5", r.getDailyTarget());      // 100 ÷ 20
        assertDecimal("50", r.getTargetSoFar());     // 100 × 10 ÷ 20
        assertFalse(r.isOnPace());                   // 40 < 50
        assertDecimal("6", r.getRemainingPerDay());  // 足りない60台 ÷ 残り10日
    }

    @Test
    void 補償台数を超えたとき_残り1日あたりは0で_順調になる() {
        GuaranteeComparison.Row r = row("20", "10", 100, 120);

        assertEquals(20L, r.getDiff());
        assertTrue(r.isOnPace());
        assertDecimal("0", r.getRemainingPerDay());
    }

    @Test
    void 残り1日あたりは切り上げる() {
        // 足りない10台 ÷ 残り3日 = 3.33… → 3.4(少なめに出さないように切り上げ)
        GuaranteeComparison.Row r = row("13", "10", 100, 90);

        assertDecimal("3.4", r.getRemainingPerDay());
    }

    @Test
    void 残りの営業日がないのに足りないとき_残り1日あたりは出せない() {
        GuaranteeComparison.Row r = row("20", "20", 100, 90);

        assertNull(r.getRemainingPerDay());
    }

    @Test
    void 営業日数が0のとき_目標は出せない() {
        GuaranteeComparison.Row r = row("0", "0", 100, 0);

        assertNull(r.getDailyTarget());
        assertNull(r.getTargetSoFar());
    }
}
