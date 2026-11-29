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
import java.util.Map;

// 画面とのやりとりだけを担当する(中身づくりや保存は GuaranteeService に任せる)
@Controller
@RequestMapping("/guarantees")
public class GuaranteeController {

    private final GuaranteeService guaranteeService;

    public GuaranteeController(GuaranteeService guaranteeService) {
        this.guaranteeService = guaranteeService;
    }

    // 保証台数の画面(copy=true なら先月の内容を入れて表示)
    @GetMapping
    public String index(@RequestParam(name = "ym", required = false) String ym,
                        @RequestParam(name = "copy", required = false, defaultValue = "false") boolean copy,
                        Model model) {
        YearMonth target = YearMonthParser.parseOrThisMonth(ym);

        GuaranteeForm form;
        if (copy) {
            YearMonth prev = target.minusMonths(1);
            form = guaranteeService.buildForm(target, prev);
            model.addAttribute("infoMessage",
                    prev.getYear() + "年" + prev.getMonthValue()
                            + "月の内容をコピーしました。「保存」を押すまで登録されません");
        } else {
            form = guaranteeService.buildForm(target, target);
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
        YearMonth target = YearMonthParser.parseOrThisMonth(guaranteeForm.getTargetMonth());

        Map<Integer, String> missing = guaranteeService.findMissingDays(guaranteeForm.getRows());
        missing.forEach((i, message) ->
                result.rejectValue("rows[" + i + "].guaranteedDays", "required", message));

        if (result.hasErrors()) {
            model.addAttribute("ym", target);
            return "guarantees/index";
        }

        guaranteeService.save(target, guaranteeForm.getRows());

        redirectAttributes.addFlashAttribute("message",
                target.getYear() + "年" + target.getMonthValue() + "月の保証台数を保存しました");
        redirectAttributes.addAttribute("ym", target.toString());
        return "redirect:/guarantees";
    }
}
