package com.example.dispatch;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

// 1か月 × 1運送会社 の保証(保証日数と、車格ごとの1日の保証台数)
@Entity
@Table(name = "guarantee",
        uniqueConstraints = @UniqueConstraint(columnNames = {"target_month", "company_id"}))
public class Guarantee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 「2026-11」の形で保存する
    @Column(name = "target_month", nullable = false, length = 7)
    private String targetMonth;

    @ManyToOne
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    private Integer guaranteedDays;
    private Integer tenTon;
    private Integer eightTon;
    private Integer fourTon;

    // 車格を指定して1日の保証台数を返す(空なら0)
    public int countFor(VehicleSize size) {
        Integer value = switch (size) {
            case TEN_TON -> tenTon;
            case EIGHT_TON -> eightTon;
            case FOUR_TON -> fourTon;
        };
        return value == null ? 0 : value;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTargetMonth() { return targetMonth; }
    public void setTargetMonth(String targetMonth) { this.targetMonth = targetMonth; }

    public Company getCompany() { return company; }
    public void setCompany(Company company) { this.company = company; }

    public Integer getGuaranteedDays() { return guaranteedDays; }
    public void setGuaranteedDays(Integer guaranteedDays) { this.guaranteedDays = guaranteedDays; }

    public Integer getTenTon() { return tenTon; }
    public void setTenTon(Integer tenTon) { this.tenTon = tenTon; }

    public Integer getEightTon() { return eightTon; }
    public void setEightTon(Integer eightTon) { this.eightTon = eightTon; }

    public Integer getFourTon() { return fourTon; }
    public void setFourTon(Integer fourTon) { this.fourTon = fourTon; }
}