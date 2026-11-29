package com.example.dispatch;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.math.BigDecimal;

// 手で直した営業日数(1か月に1つ)。登録がない月は自動計算を使う
@Entity
public class BusinessDays {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 「2026-11」の形で保存する
    @Column(name = "target_month", nullable = false, unique = true, length = 7)
    private String targetMonth;

    @Column(nullable = false, precision = 4, scale = 1)
    private BigDecimal businessDays;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTargetMonth() { return targetMonth; }
    public void setTargetMonth(String targetMonth) { this.targetMonth = targetMonth; }

    public BigDecimal getBusinessDays() { return businessDays; }
    public void setBusinessDays(BigDecimal businessDays) { this.businessDays = businessDays; }
}
