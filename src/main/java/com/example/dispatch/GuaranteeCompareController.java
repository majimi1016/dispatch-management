package com.example.dispatch;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Controller
@RequestMapping("/guarantees/compare")
public class GuaranteeCompareController {

    private static final BigDecimal MAX_DAYS = new BigDecimal("31");

    private final GuaranteeRepository guaranteeRepository;
    private final DispatchRepository dispatchRepository;
    private final CompanyRepository companyRepository;
    private final BusinessDaysRepository businessDaysRepository;

    public GuaranteeCompareController(GuaranteeRepository guaranteeRepository,
                                      DispatchRepository dispatchRepository,
                                      CompanyRepository companyRepository,
                                      BusinessDaysRepository businessDaysRepository) {
        this.guaranteeRepository = guaranteeRepository;
        this.dispatchRepository = dispatchRepository;
        this.companyRepository = companyRepository;
        this.businessDaysRepository = businessDaysRepository;
    }

    // 保証との比較の画面
    @GetMapping
    public String index(@RequestParam(name = "ym", required = false) String ym, Model model) {
        YearMonth target = parseYearMonth(ym);
        LocalDate today = LocalDate.now();

        // ----- 営業日数 -----
        BigDecimal autoTotal = BusinessCalendar.daysOfMonth(target);
        BusinessDays manual = businessDaysRepository.findByTargetMonth(target.toString()).orElse(null);
        BigDecimal totalDays = (manual != null) ? manual.getBusinessDays() : autoTotal;

        // 今日までの営業日数(今日も含める)
        BigDecimal elapsedDays;
        if (today.isBefore(target.atDay(1))) {
            elapsedDays = BigDecimal.ZERO;              // まだ始まっていない月
        } else if (today.isAfter(target.atEndOfMonth())) {
            elapsedDays = totalDays;                    // 終わった月
        } else {
            BigDecimal autoElapsed = BusinessCalendar.daysUntil(target, today);
            if (manual == null || autoTotal.signum() == 0) {
                elapsedDays = autoElapsed;
            } else {
                // 手で直した月は、自動の進み具合の割合で計算する
                elapsedDays = autoElapsed.multiply(totalDays)
                        .divide(autoTotal, 1, RoundingMode.HALF_UP);
            }
        }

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

        model.addAttribute("ym", target);
        model.addAttribute("autoTotal", autoTotal);
        model.addAttribute("manualDays", manual == null ? null : manual.getBusinessDays());
        model.addAttribute("comparison", comparison);
        return "guarantees/compare";
    }

    // 営業日数を手で直す(空で送ると自動に戻す)
    @PostMapping("/business-days")
    public String saveBusinessDays(@RequestParam("ym") String ym,
                                   @RequestParam(name = "businessDays", required = false) BigDecimal businessDays,
                                   RedirectAttributes redirectAttributes) {
        YearMonth target = parseYearMonth(ym);
        BusinessDays saved = businessDaysRepository.findByTargetMonth(target.toString()).orElse(null);

        if (businessDays == null) {
            if (saved != null) {
                businessDaysRepository.delete(saved);
            }
            redirectAttributes.addFlashAttribute("message", "営業日数を自動計算に戻しました");
        } else if (businessDays.signum() < 0 || businessDays.compareTo(MAX_DAYS) > 0) {
            redirectAttributes.addFlashAttribute("errorMessage", "営業日数は0〜31の間で入力してください");
        } else {
            if (saved == null) {
                saved = new BusinessDays();
                saved.setTargetMonth(target.toString());
            }
            saved.setBusinessDays(businessDays.setScale(1, RoundingMode.HALF_UP));
            businessDaysRepository.save(saved);
            redirectAttributes.addFlashAttribute("message", "営業日数を保存しました");
        }

        redirectAttributes.addAttribute("ym", target.toString());
        return "redirect:/guarantees/compare";
    }

    private String key(Long companyId, VehicleSize size) {
        return companyId + "|" + size;
    }

    // 「2026-11」の形の文字を年月にする(空や変な形なら今月)
    private YearMonth parseYearMonth(String ym) {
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
