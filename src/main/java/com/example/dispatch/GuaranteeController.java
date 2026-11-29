package com.example.dispatch;

import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/guarantees")
public class GuaranteeController {

    private final GuaranteeRepository repository;
    private final CompanyRepository companyRepository;

    public GuaranteeController(GuaranteeRepository repository,
                               CompanyRepository companyRepository) {
        this.repository = repository;
        this.companyRepository = companyRepository;
    }

    // 保証台数の画面(copy=true なら先月の内容を入れて表示)
    @GetMapping
    public String index(@RequestParam(name = "ym", required = false) String ym,
                        @RequestParam(name = "copy", required = false, defaultValue = "false") boolean copy,
                        Model model) {
        YearMonth target = parseYearMonth(ym);

        GuaranteeForm form;
        if (copy) {
            YearMonth prev = target.minusMonths(1);
            form = buildForm(target, prev);
            model.addAttribute("infoMessage",
                    prev.getYear() + "年" + prev.getMonthValue()
                            + "月の内容をコピーしました。「保存」を押すまで登録されません");
        } else {
            form = buildForm(target, target);
        }

        model.addAttribute("guaranteeForm", form);
        model.addAttribute("ym", target);
        return "guarantees/index";
    }

    // 保存処理
    @PostMapping
    public String save(@Valid @ModelAttribute GuaranteeForm guaranteeForm,
                       BindingResult result,
                       Model model,
                       RedirectAttributes redirectAttributes) {
        YearMonth target = parseYearMonth(guaranteeForm.getTargetMonth());
        List<GuaranteeRow> rows = guaranteeForm.getRows();

        // 台数があるのに保証日数が空ならエラー
        for (int i = 0; i < rows.size(); i++) {
            GuaranteeRow row = rows.get(i);
            if (row.hasAnyCount() && row.getGuaranteedDays() == null) {
                result.rejectValue("rows[" + i + "].guaranteedDays", "required",
                        "保証日数を入れてください");
            }
        }

        if (result.hasErrors()) {
            model.addAttribute("ym", target);
            return "guarantees/index";
        }

        // 今その月に登録されている保証を、運送会社IDで引けるようにする
        Map<Long, Guarantee> existing = new HashMap<>();
        for (Guarantee g : repository.findByTargetMonth(target.toString())) {
            existing.put(g.getCompany().getId(), g);
        }

        for (GuaranteeRow row : rows) {
            Guarantee g = existing.get(row.getCompanyId());

            // 全部空なら「保証なし」→ 前に登録があれば消す
            if (row.isEmpty()) {
                if (g != null) {
                    repository.delete(g);
                }
                continue;
            }

            if (g == null) {
                Company company = companyRepository.findById(row.getCompanyId()).orElse(null);
                if (company == null) {
                    continue;
                }
                g = new Guarantee();
                g.setTargetMonth(target.toString());
                g.setCompany(company);
            }
            g.setGuaranteedDays(row.getGuaranteedDays());
            g.setTenTon(row.getTenTon());
            g.setEightTon(row.getEightTon());
            g.setFourTon(row.getFourTon());
            repository.save(g);
        }

        redirectAttributes.addFlashAttribute("message",
                target.getYear() + "年" + target.getMonthValue() + "月の保証台数を保存しました");
        redirectAttributes.addAttribute("ym", target.toString());
        return "redirect:/guarantees";
    }

    // 全運送会社の行を作り、source の月に登録があれば値を入れる
    private GuaranteeForm buildForm(YearMonth target, YearMonth source) {
        Map<Long, Guarantee> saved = new HashMap<>();
        for (Guarantee g : repository.findByTargetMonth(source.toString())) {
            saved.put(g.getCompany().getId(), g);
        }

        List<Company> companies = new ArrayList<>(companyRepository.findAll());
        companies.sort(Comparator.comparing(Company::getType)
                .thenComparing(Company::getName));

        GuaranteeForm form = new GuaranteeForm();
        form.setTargetMonth(target.toString());
        for (Company c : companies) {
            GuaranteeRow row = new GuaranteeRow();
            row.setCompanyId(c.getId());
            row.setCompanyName(c.getName());
            row.setCompanyTypeLabel(c.getType().getLabel());
            Guarantee g = saved.get(c.getId());
            if (g != null) {
                row.setGuaranteedDays(g.getGuaranteedDays());
                row.setTenTon(g.getTenTon());
                row.setEightTon(g.getEightTon());
                row.setFourTon(g.getFourTon());
            }
            form.getRows().add(row);
        }
        return form;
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
