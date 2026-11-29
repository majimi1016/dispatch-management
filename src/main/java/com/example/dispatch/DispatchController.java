package com.example.dispatch;

import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

// 画面とのやりとりだけを担当する(計算や保存は DispatchService に任せる)
@Controller
@RequestMapping("/dispatches")
public class DispatchController {

    private final DispatchService dispatchService;
    private final CompanyRepository companyRepository;
    private final CustomerRepository customerRepository;
    private final ItemRepository itemRepository;

    public DispatchController(DispatchService dispatchService,
                              CompanyRepository companyRepository,
                              CustomerRepository customerRepository,
                              ItemRepository itemRepository) {
        this.dispatchService = dispatchService;
        this.companyRepository = companyRepository;
        this.customerRepository = customerRepository;
        this.itemRepository = itemRepository;
    }

    // 画面で使う選択肢
    @ModelAttribute("companies")
    public List<Company> companies() {
        return companyRepository.findAllByOrderByNameAsc();
    }

    @ModelAttribute("customers")
    public List<Customer> customers() {
        return customerRepository.findAllByOrderByNameAsc();
    }

    @ModelAttribute("items")
    public List<Item> items() {
        return itemRepository.findAllByOrderByNameAsc();
    }

    @ModelAttribute("vehicleSizes")
    public VehicleSize[] vehicleSizes() {
        return VehicleSize.values();
    }

    @ModelAttribute("shifts")
    public Shift[] shifts() {
        return Shift.values();
    }

    // 配達一覧(日付の指定がなければ今日)
    @GetMapping
    public String list(@RequestParam(name = "date", required = false)
                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                       Model model) {
        DailyDispatches daily = dispatchService.findByDate(date == null ? LocalDate.now() : date);

        model.addAttribute("date", daily.getDate());
        model.addAttribute("dispatches", daily.getDispatches());
        model.addAttribute("sizeTotals", daily.getSizeTotals());
        model.addAttribute("grandTotal", daily.getGrandTotal());
        return "dispatches/list";
    }

    // 配車表(月別)
    @GetMapping("/monthly")
    public String monthly(@RequestParam(name = "ym", required = false) String ym,
                          @RequestParam(name = "shift", required = false) Shift shift,
                          Model model) {
        YearMonth target = YearMonthParser.parseOrThisMonth(ym);

        model.addAttribute("ym", target);
        model.addAttribute("shift", shift);
        model.addAttribute("summary", dispatchService.monthlySummary(target, shift));
        return "dispatches/monthly";
    }

    // 配達の年別まとめ
    @GetMapping("/yearly")
    public String yearly(@RequestParam(name = "year", required = false) Integer year,
                         @RequestParam(name = "view", required = false) String view,
                         Model model) {
        int targetYear = (year == null) ? LocalDate.now().getYear() : year;
        YearlySummary summary = dispatchService.yearlySummary(targetYear, view);

        model.addAttribute("year", targetYear);
        model.addAttribute("view", summary.getView());
        model.addAttribute("summary", summary);
        return "dispatches/yearly";
    }

    // 配達入力画面
    @GetMapping("/new")
    public String newForm(Model model) {
        DispatchForm form = new DispatchForm();
        form.setShift(Shift.DAY);
        form.getLines().add(new DispatchLine());
        model.addAttribute("dispatchForm", form);
        return "dispatches/form";
    }

    // 登録処理
    @PostMapping
    public String create(@Valid @ModelAttribute DispatchForm dispatchForm,
                         BindingResult result,
                         RedirectAttributes redirectAttributes) {

        Map<Integer, String> duplicates = dispatchService.findDuplicateLines(dispatchForm.getLines());
        duplicates.forEach((i, message) ->
                result.rejectValue("lines[" + i + "].vehicleSize", "duplicate", message));

        if (result.hasErrors()) {
            return "dispatches/form";
        }

        int count = dispatchService.register(dispatchForm);
        redirectAttributes.addFlashAttribute("message", count + "件の配達を登録しました");
        redirectAttributes.addAttribute("date", dispatchForm.getDispatchDate().toString());
        return "redirect:/dispatches";
    }

    // 編集画面
    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable("id") Long id, Model model) {
        Dispatch dispatch = findDispatch(id);
        model.addAttribute("dispatchId", id);
        model.addAttribute("dispatchEditForm", DispatchEditForm.from(dispatch));
        return "dispatches/edit";
    }

    // 更新処理
    @PostMapping("/{id}/edit")
    public String update(@PathVariable("id") Long id,
                         @Valid @ModelAttribute DispatchEditForm dispatchEditForm,
                         BindingResult result,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        Dispatch dispatch = findDispatch(id);

        if (result.hasErrors()) {
            model.addAttribute("dispatchId", id);
            return "dispatches/edit";
        }

        dispatchService.update(dispatch, dispatchEditForm);

        redirectAttributes.addFlashAttribute("message", "配達を更新しました");
        redirectAttributes.addAttribute("date", dispatch.getDispatchDate().toString());
        return "redirect:/dispatches";
    }

    // 削除処理
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable("id") Long id,
                         RedirectAttributes redirectAttributes) {
        Dispatch dispatch = findDispatch(id);
        LocalDate date = dispatch.getDispatchDate();

        dispatchService.delete(dispatch);

        redirectAttributes.addFlashAttribute("message", "配達を削除しました");
        redirectAttributes.addAttribute("date", date.toString());
        return "redirect:/dispatches";
    }

    // IDで配達を探す(見つからなければ404のエラー画面)
    private Dispatch findDispatch(Long id) {
        return dispatchService.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
