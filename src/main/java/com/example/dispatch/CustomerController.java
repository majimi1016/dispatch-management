package com.example.dispatch;

import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/customers")
public class CustomerController {

    private final CustomerRepository repository;

    public CustomerController(CustomerRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public String index(Model model) {
        model.addAttribute("customer", new Customer());
        model.addAttribute("customers", repository.findAllByOrderByNameAsc());
        return "customers/index";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute Customer customer, BindingResult result,
                         Model model, RedirectAttributes redirectAttributes) {
        if (!result.hasFieldErrors("name") && repository.existsByName(customer.getName())) {
            result.rejectValue("name", "duplicate", "「" + customer.getName() + "」はすでに登録されています");
        }
        if (result.hasErrors()) {
            model.addAttribute("customers", repository.findAllByOrderByNameAsc());
            return "customers/index";
        }
        repository.save(customer);
        redirectAttributes.addFlashAttribute("message", "「" + customer.getName() + "」を登録しました");
        return "redirect:/customers";
    }
}