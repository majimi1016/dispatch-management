package com.example.dispatch;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

// 画面とのやりとりだけを担当する(計算は GuaranteeCompareService に任せる)
@Controller
@RequestMapping("/guarantees/compare")
public class GuaranteeCompareController {

    private final GuaranteeCompareService compareService;

    public GuaranteeCompareController(GuaranteeCompareService compareService) {
        this.compareService = compareService;
    }

    // 保証との比較の画面
    @GetMapping
    public String index(@RequestParam(name = "ym", required = false) String ym, Model model) {
        YearMonth target = YearMonthParser.parseOrThisMonth(ym);

        model.addAttribute("ym", target);
        model.addAttribute("autoTotal", BusinessCalendar.daysOfMonth(target));
        model.addAttribute("manualDays", compareService.findManualDays(target));
        model.addAttribute("comparison", compareService.compare(target, LocalDate.now()));
        return "guarantees/compare";
    }

    // 営業日数を手で直す(空で送ると自動に戻す)
    @PostMapping("/business-days")
    public String saveBusinessDays(@RequestParam("ym") String ym,
                                   @RequestParam(name = "businessDays", required = false) BigDecimal businessDays,
                                   RedirectAttributes redirectAttributes) {
        YearMonth target = YearMonthParser.parseOrThisMonth(ym);

        try {
            compareService.saveBusinessDays(target, businessDays);
            redirectAttributes.addFlashAttribute("message",
                    businessDays == null ? "営業日数を自動計算に戻しました" : "営業日数を保存しました");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }

        redirectAttributes.addAttribute("ym", target.toString());
        return "redirect:/guarantees/compare";
    }
}
