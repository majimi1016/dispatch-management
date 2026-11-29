package com.example.dispatch;

import jakarta.validation.Valid;

import java.util.ArrayList;
import java.util.List;

// 保証台数の画面全体(年月 + 運送会社ごとの行)
public class GuaranteeForm {

    private String targetMonth;

    @Valid
    private List<GuaranteeRow> rows = new ArrayList<>();

    public String getTargetMonth() { return targetMonth; }
    public void setTargetMonth(String targetMonth) { this.targetMonth = targetMonth; }

    public List<GuaranteeRow> getRows() { return rows; }
    public void setRows(List<GuaranteeRow> rows) { this.rows = rows; }
}
