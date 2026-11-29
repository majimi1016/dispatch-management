package com.example.dispatch;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

// 1日分の配達一覧と、車格ごとの合計
public class DailyDispatches {

    private final LocalDate date;
    private final List<Dispatch> dispatches;
    private final Map<VehicleSize, Integer> sizeTotals;
    private final int grandTotal;

    public DailyDispatches(LocalDate date, List<Dispatch> dispatches,
                           Map<VehicleSize, Integer> sizeTotals, int grandTotal) {
        this.date = date;
        this.dispatches = dispatches;
        this.sizeTotals = sizeTotals;
        this.grandTotal = grandTotal;
    }

    public LocalDate getDate() { return date; }
    public List<Dispatch> getDispatches() { return dispatches; }
    public Map<VehicleSize, Integer> getSizeTotals() { return sizeTotals; }
    public int getGrandTotal() { return grandTotal; }
}
