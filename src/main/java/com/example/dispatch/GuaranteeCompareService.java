package com.example.dispatch;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 保証との比較の計算と、営業日数の保存をまとめたクラス
@Service
public class GuaranteeCompareService {

    private static final BigDecimal MAX_DAYS = new BigDecimal("31");

    private final GuaranteeRepository guaranteeRepository;
    private final DispatchRepository dispatchRepository;
    private final CompanyRepository companyRepository;
    private final BusinessDaysRepository businessDaysRepository;

    public GuaranteeCompareService(GuaranteeRepository guaranteeRepository,
                                   DispatchRepository dispatchRepository,
                                   CompanyRepository companyRepository,
                                   BusinessDaysRepository businessDaysRepository) {
        this.guaranteeRepository = guaranteeRepository;
        this.dispatchRepository = dispatchRepository;
        this.companyRepository = companyRepository;
        this.businessDaysRepository = businessDaysRepository;
    }

    // 手で直した営業日数(なければ null)
    @Transactional(readOnly = true)
    public BigDecimal findManualDays(YearMonth target) {
        return businessDaysRepository.findByTargetMonth(target.toString())
                .map(BusinessDays::getBusinessDays)
                .orElse(null);
    }

    // 保証との比較を計算する
    // today を外から渡すのは、テストで「11月15日の時点」のように日付を決めて確かめられるようにするため
    @Transactional(readOnly = true)
    public GuaranteeComparison compare(YearMonth target, LocalDate today) {

        // ----- 営業日数 -----
        BigDecimal autoTotal = BusinessCalendar.daysOfMonth(target);
        BigDecimal manual = findManualDays(target);
        BigDecimal totalDays = (manual != null) ? manual : autoTotal;
        BigDecimal elapsedDays = elapsedDays(target, today, autoTotal, manual, totalDays);

        // ----- 実績(運送会社|車格 → 台数、昼夜合算) -----
        Map<String, Long> actuals = new HashMap<>();
        Set<Long> companyIds = new HashSet<>();
        for (DispatchRepository.DailyCount r :
                dispatchRepository.sumDaily(target.atDay(1), target.atEndOfMonth(), null)) {
            if (r.getCompanyId() == null || r.getVehicleSize() == null || r.getTotal() == null) {
                continue;
            }
            actuals.merge(key(r.getCompanyId(), r.getVehicleSize()), r.getTotal(), Long::sum);
            companyIds.add(r.getCompanyId());
        }

        // ----- 保証がある行 -----
        GuaranteeComparison comparison = new GuaranteeComparison(totalDays, elapsedDays);
        Set<String> guaranteedKeys = new HashSet<>();

        List<Guarantee> guarantees = new ArrayList<>(guaranteeRepository.findByTargetMonth(target.toString()));
        guarantees.sort(Comparator.comparing((Guarantee g) -> g.getCompany().getType())
                .thenComparing(g -> g.getCompany().getName()));

        for (Guarantee g : guarantees) {
            int days = (g.getGuaranteedDays() == null) ? 0 : g.getGuaranteedDays();
            for (VehicleSize size : VehicleSize.values()) {
                int perDay = g.countFor(size);
                if (perDay <= 0) {
                    continue;
                }
                String k = key(g.getCompany().getId(), size);
                guaranteedKeys.add(k);
                comparison.addRow(g.getCompany(), size, days * perDay, actuals.getOrDefault(k, 0L));
            }
        }

        // ----- 保証のない実績 -----
        List<Company> companies = new ArrayList<>(companyRepository.findAllById(companyIds));
        companies.sort(Comparator.comparing(Company::getType).thenComparing(Company::getName));
        for (Company c : companies) {
            for (VehicleSize size : VehicleSize.values()) {
                String k = key(c.getId(), size);
                Long actual = actuals.get(k);
                if (actual != null && actual > 0 && !guaranteedKeys.contains(k)) {
                    comparison.addExtraRow(c, size, actual);
                }
            }
        }
        return comparison;
    }

    // 今日までの営業日数(今日も含める)
    private BigDecimal elapsedDays(YearMonth target, LocalDate today,
                                   BigDecimal autoTotal, BigDecimal manual, BigDecimal totalDays) {
        if (today.isBefore(target.atDay(1))) {
            return BigDecimal.ZERO;              // まだ始まっていない月
        }
        if (today.isAfter(target.atEndOfMonth())) {
            return totalDays;                    // 終わった月
        }
        BigDecimal autoElapsed = BusinessCalendar.daysUntil(target, today);
        if (manual == null || autoTotal.signum() == 0) {
            return autoElapsed;
        }
        // 手で直した月は、自動の進み具合の割合で計算する
        return autoElapsed.multiply(totalDays).divide(autoTotal, 1, RoundingMode.HALF_UP);
    }

    // 営業日数を保存する(null なら自動計算に戻す)
    // 0〜31 の範囲でなければ IllegalArgumentException
    @Transactional
    public void saveBusinessDays(YearMonth target, BigDecimal businessDays) {
        BusinessDays saved = businessDaysRepository.findByTargetMonth(target.toString()).orElse(null);

        if (businessDays == null) {
            if (saved != null) {
                businessDaysRepository.delete(saved);
            }
            return;
        }
        if (businessDays.signum() < 0 || businessDays.compareTo(MAX_DAYS) > 0) {
            throw new IllegalArgumentException("営業日数は0〜31の間で入力してください");
        }
        if (saved == null) {
            saved = new BusinessDays();
            saved.setTargetMonth(target.toString());
        }
        saved.setBusinessDays(businessDays.setScale(1, RoundingMode.HALF_UP));
        businessDaysRepository.save(saved);
    }

    private String key(Long companyId, VehicleSize size) {
        return companyId + "|" + size;
    }
}
