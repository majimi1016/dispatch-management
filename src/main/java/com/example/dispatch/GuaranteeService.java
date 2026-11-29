package com.example.dispatch;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 保証台数の登録の処理をまとめたクラス
@Service
public class GuaranteeService {

    private final GuaranteeRepository repository;
    private final CompanyRepository companyRepository;

    public GuaranteeService(GuaranteeRepository repository,
                            CompanyRepository companyRepository) {
        this.repository = repository;
        this.companyRepository = companyRepository;
    }

    // 全運送会社の行を作り、source の月に登録があれば値を入れる
    // (target と source が同じなら「その月の内容」、source が先月なら「先月のコピー」)
    @Transactional(readOnly = true)
    public GuaranteeForm buildForm(YearMonth target, YearMonth source) {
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

    // 台数があるのに保証日数が空の行を探して、行の番号とメッセージを返す
    public Map<Integer, String> findMissingDays(List<GuaranteeRow> rows) {
        Map<Integer, String> errors = new LinkedHashMap<>();
        for (int i = 0; i < rows.size(); i++) {
            GuaranteeRow row = rows.get(i);
            if (row.hasAnyCount() && row.getGuaranteedDays() == null) {
                errors.put(i, "保証日数を入れてください");
            }
        }
        return errors;
    }

    // 保存する(全部空の行は「保証なし」として、前の登録を消す)
    @Transactional
    public void save(YearMonth target, List<GuaranteeRow> rows) {
        Map<Long, Guarantee> existing = new HashMap<>();
        for (Guarantee g : repository.findByTargetMonth(target.toString())) {
            existing.put(g.getCompany().getId(), g);
        }

        for (GuaranteeRow row : rows) {
            Guarantee g = existing.get(row.getCompanyId());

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
    }
}
