package com.example.dispatch;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

// 保証台数の画面の1行(1運送会社ぶん)
public class GuaranteeRow {

    private Long companyId;
    private String companyName;
    private String companyTypeLabel;

    @Min(value = 0, message = "保証日数は0以上で入力してください")
    @Max(value = 31, message = "保証日数は31以下で入力してください")
    private Integer guaranteedDays;

    @Min(value = 0, message = "台数は0以上で入力してください")
    private Integer tenTon;

    @Min(value = 0, message = "台数は0以上で入力してください")
    private Integer eightTon;

    @Min(value = 0, message = "台数は0以上で入力してください")
    private Integer fourTon;

    // 台数がどれか1つでも1以上か
    public boolean hasAnyCount() {
        return positive(tenTon) || positive(eightTon) || positive(fourTon);
    }

    // 日数も台数も全部空(または0)か
    public boolean isEmpty() {
        return !positive(guaranteedDays) && !hasAnyCount();
    }

    private boolean positive(Integer value) {
        return value != null && value > 0;
    }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public String getCompanyTypeLabel() { return companyTypeLabel; }
    public void setCompanyTypeLabel(String companyTypeLabel) { this.companyTypeLabel = companyTypeLabel; }

    public Integer getGuaranteedDays() { return guaranteedDays; }
    public void setGuaranteedDays(Integer guaranteedDays) { this.guaranteedDays = guaranteedDays; }

    public Integer getTenTon() { return tenTon; }
    public void setTenTon(Integer tenTon) { this.tenTon = tenTon; }

    public Integer getEightTon() { return eightTon; }
    public void setEightTon(Integer eightTon) { this.eightTon = eightTon; }

    public Integer getFourTon() { return fourTon; }
    public void setFourTon(Integer fourTon) { this.fourTon = fourTon; }
}
