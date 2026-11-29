package com.example.dispatch;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

// 保証との比較の画面に出す中身
public class GuaranteeComparison {

    private final BigDecimal totalDays;    // この月の営業日数
    private final BigDecimal elapsedDays;  // 今日までの営業日数
    private final BigDecimal remainingDays; // 残りの営業日数
    private final List<Row> rows = new ArrayList<>();          // 保証がある行
    private final List<ExtraRow> extraRows = new ArrayList<>(); // 保証のない実績

    public GuaranteeComparison(BigDecimal totalDays, BigDecimal elapsedDays) {
        this.totalDays = totalDays;
        this.elapsedDays = elapsedDays;
        BigDecimal remaining = totalDays.subtract(elapsedDays);
        this.remainingDays = remaining.signum() < 0 ? BigDecimal.ZERO : remaining;
    }

    public void addRow(Company company, VehicleSize size, int guaranteed, long actual) {
        rows.add(new Row(company, size, guaranteed, actual));
    }

    public void addExtraRow(Company company, VehicleSize size, long actual) {
        extraRows.add(new ExtraRow(company, size, actual));
    }

    public BigDecimal getTotalDays() { return totalDays; }
    public BigDecimal getElapsedDays() { return elapsedDays; }
    public BigDecimal getRemainingDays() { return remainingDays; }
    public List<Row> getRows() { return rows; }
    public List<ExtraRow> getExtraRows() { return extraRows; }

    // 保証がある 運送会社×車格 の1行
    public class Row {
        private final Company company;
        private final VehicleSize size;
        private final int guaranteed; // 補償台数(保証日数 × 1日の保証台数)
        private final long actual;    // 実績

        Row(Company company, VehicleSize size, int guaranteed, long actual) {
            this.company = company;
            this.size = size;
            this.guaranteed = guaranteed;
            this.actual = actual;
        }

        public Company getCompany() { return company; }
        public VehicleSize getSize() { return size; }
        public int getGuaranteed() { return guaranteed; }
        public long getActual() { return actual; }

        // 過不足(マイナスなら足りない)
        public long getDiff() {
            return actual - guaranteed;
        }

        // 1日の目標 = 補償台数 ÷ 営業日数
        public BigDecimal getDailyTarget() {
            if (totalDays.signum() == 0) {
                return null;
            }
            return BigDecimal.valueOf(guaranteed).divide(totalDays, 1, RoundingMode.HALF_UP);
        }

        // ここまでの目標 = 補償台数 × 今日までの営業日数 ÷ 営業日数
        public BigDecimal getTargetSoFar() {
            if (totalDays.signum() == 0) {
                return null;
            }
            return BigDecimal.valueOf(guaranteed).multiply(elapsedDays)
                    .divide(totalDays, 1, RoundingMode.HALF_UP);
        }

        // ここまでの目標に届いているか
        public boolean isOnPace() {
            BigDecimal target = getTargetSoFar();
            return target == null || BigDecimal.valueOf(actual).compareTo(target) >= 0;
        }

        // 残り1日あたり = 足りない台数 ÷ 残りの営業日数
        // 足りていれば 0、残りの営業日がないのに足りなければ null
        public BigDecimal getRemainingPerDay() {
            long shortage = guaranteed - actual;
            if (shortage <= 0) {
                return BigDecimal.ZERO;
            }
            if (remainingDays.signum() == 0) {
                return null;
            }
            return BigDecimal.valueOf(shortage).divide(remainingDays, 1, RoundingMode.UP);
        }
    }

    // 保証のない実績の1行
    public static class ExtraRow {
        private final Company company;
        private final VehicleSize size;
        private final long actual;

        ExtraRow(Company company, VehicleSize size, long actual) {
            this.company = company;
            this.size = size;
            this.actual = actual;
        }

        public Company getCompany() { return company; }
        public VehicleSize getSize() { return size; }
        public long getActual() { return actual; }
    }
}
