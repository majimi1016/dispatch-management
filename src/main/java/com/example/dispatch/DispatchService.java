package com.example.dispatch;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// 配達の登録・集計の処理をまとめたクラス(Controller からはここを呼ぶ)
@Service
public class DispatchService {

    private final DispatchRepository repository;
    private final CompanyRepository companyRepository;
    private final CustomerRepository customerRepository;
    private final ItemRepository itemRepository;

    public DispatchService(DispatchRepository repository,
                           CompanyRepository companyRepository,
                           CustomerRepository customerRepository,
                           ItemRepository itemRepository) {
        this.repository = repository;
        this.companyRepository = companyRepository;
        this.customerRepository = customerRepository;
        this.itemRepository = itemRepository;
    }

    // ===== 配達一覧 =====

    // 指定した日の配達と、車格ごとの合計
    @Transactional(readOnly = true)
    public DailyDispatches findByDate(LocalDate date) {
        List<Dispatch> dispatches =
                repository.findByDispatchDateOrderByShiftAscCustomerNameAscCompanyNameAscIdAsc(date);

        Map<VehicleSize, Integer> sizeTotals = new EnumMap<>(VehicleSize.class);
        int grandTotal = 0;
        for (Dispatch d : dispatches) {
            if (d.getVehicleSize() != null && d.getQuantity() != null) {
                sizeTotals.merge(d.getVehicleSize(), d.getQuantity(), Integer::sum);
                grandTotal += d.getQuantity();
            }
        }
        return new DailyDispatches(date, dispatches, sizeTotals, grandTotal);
    }

    // ===== 配車表(月別) =====

    @Transactional(readOnly = true)
    public MonthlySummary monthlySummary(YearMonth target, Shift shift) {
        List<DispatchRepository.DailyCount> rows =
                repository.sumDaily(target.atDay(1), target.atEndOfMonth(), shift);

        Set<Long> companyIds = new HashSet<>();
        for (DispatchRepository.DailyCount r : rows) {
            if (r.getCompanyId() != null) {
                companyIds.add(r.getCompanyId());
            }
        }
        return new MonthlySummary(target, sortCompanies(companyRepository.findAllById(companyIds)), rows);
    }

    // ===== 年別まとめ =====

    // view:company(運送会社別)/ customer(お客さん別)/ size(車格別)/ item(品目別)
    @Transactional(readOnly = true)
    public YearlySummary yearlySummary(int year, String view) {
        List<DispatchRepository.MonthlyCount> rows = repository.sumMonthly(
                LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));

        String targetView = switch (view == null ? "" : view) {
            case "size", "item", "customer" -> view;
            default -> "company";
        };

        List<SummaryColumn> columns = switch (targetView) {
            case "size" -> sizeColumns();
            case "item" -> itemColumns(rows);
            case "customer" -> customerColumns(rows);
            default -> companyColumns(rows);
        };
        return new YearlySummary(year, targetView, columns, rows);
    }

    private List<SummaryColumn> sizeColumns() {
        List<SummaryColumn> columns = new ArrayList<>();
        for (VehicleSize s : VehicleSize.values()) {
            columns.add(new SummaryColumn(s.name(), s.getLabel(), null));
        }
        return columns;
    }

    private List<SummaryColumn> itemColumns(List<DispatchRepository.MonthlyCount> rows) {
        Set<Long> ids = new HashSet<>();
        boolean hasNone = false;
        for (DispatchRepository.MonthlyCount r : rows) {
            if (r.getItemId() == null) {
                hasNone = true;
            } else {
                ids.add(r.getItemId());
            }
        }
        List<Item> items = new ArrayList<>(itemRepository.findAllById(ids));
        items.sort(Comparator.comparing(Item::getName));

        List<SummaryColumn> columns = new ArrayList<>();
        for (Item i : items) {
            columns.add(new SummaryColumn("i" + i.getId(), i.getName(), null));
        }
        if (hasNone) {
            columns.add(new SummaryColumn("i-", "(品目なし)", null));
        }
        return columns;
    }

    private List<SummaryColumn> customerColumns(List<DispatchRepository.MonthlyCount> rows) {
        Set<Long> ids = new HashSet<>();
        boolean hasNone = false;
        for (DispatchRepository.MonthlyCount r : rows) {
            if (r.getCustomerId() == null) {
                hasNone = true;
            } else {
                ids.add(r.getCustomerId());
            }
        }
        List<Customer> customers = new ArrayList<>(customerRepository.findAllById(ids));
        customers.sort(Comparator.comparing(Customer::getName));

        List<SummaryColumn> columns = new ArrayList<>();
        for (Customer c : customers) {
            columns.add(new SummaryColumn("u" + c.getId(), c.getName(), null));
        }
        if (hasNone) {
            columns.add(new SummaryColumn("u-", "(お客さんなし)", null));
        }
        return columns;
    }

    private List<SummaryColumn> companyColumns(List<DispatchRepository.MonthlyCount> rows) {
        Set<Long> ids = new HashSet<>();
        for (DispatchRepository.MonthlyCount r : rows) {
            if (r.getCompanyId() != null) {
                ids.add(r.getCompanyId());
            }
        }
        List<SummaryColumn> columns = new ArrayList<>();
        for (Company c : sortCompanies(companyRepository.findAllById(ids))) {
            columns.add(new SummaryColumn("c" + c.getId(),
                    c.getName() + "(" + c.getType().getLabel() + ")", c.getType()));
        }
        return columns;
    }

    // 社内 → 社外、名前順に並べる
    private List<Company> sortCompanies(Iterable<Company> found) {
        List<Company> companies = new ArrayList<>();
        found.forEach(companies::add);
        companies.sort(Comparator.comparing(Company::getType).thenComparing(Company::getName));
        return companies;
    }

    // ===== 登録 =====

    // 同じ「運送会社+車格」の行が2つ以上あれば、その行の番号とメッセージを返す
    public Map<Integer, String> findDuplicateLines(List<DispatchLine> lines) {
        Map<Integer, String> errors = new LinkedHashMap<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < lines.size(); i++) {
            DispatchLine line = lines.get(i);
            if (line == null || line.getCompany() == null || line.getVehicleSize() == null) {
                continue;
            }
            String key = line.getCompany().getId() + "|" + line.getVehicleSize();
            if (!seen.add(key)) {
                errors.put(i, "「" + line.getCompany().getName() + "」の「"
                        + line.getVehicleSize().getLabel()
                        + "」が2行あります。1行にまとめてください");
            }
        }
        return errors;
    }

    // 1行ごとに配達を1件ずつ保存して、保存した件数を返す
    @Transactional
    public int register(DispatchForm form) {
        List<Dispatch> dispatches = new ArrayList<>();
        for (DispatchLine line : form.getLines()) {
            Dispatch d = new Dispatch();
            d.setDispatchDate(form.getDispatchDate());
            d.setShift(form.getShift());
            d.setCustomer(form.getCustomer());
            d.setItem(form.getItem());
            d.setDestination(form.getDestination());
            d.setRemarks(form.getRemarks());
            d.setCompany(line.getCompany());
            d.setVehicleSize(line.getVehicleSize());
            d.setQuantity(line.getQuantity());
            dispatches.add(d);
        }
        repository.saveAll(dispatches);
        return dispatches.size();
    }

    // ===== 編集・削除 =====

    @Transactional(readOnly = true)
    public Optional<Dispatch> findById(Long id) {
        return repository.findById(id);
    }

    @Transactional
    public void update(Dispatch dispatch, DispatchEditForm form) {
        form.applyTo(dispatch);
        repository.save(dispatch);
    }

    @Transactional
    public void delete(Dispatch dispatch) {
        repository.delete(dispatch);
    }
}
