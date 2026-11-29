package com.example.dispatch;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// 配達の登録と集計のテスト
@SpringBootTest
@Transactional
class DispatchServiceTest {

    @Autowired
    private DispatchService service;
    @Autowired
    private CompanyRepository companyRepository;
    @Autowired
    private CustomerRepository customerRepository;

    private Company aUnyu;
    private Company bUnso;
    private Customer yamada;

    @BeforeEach
    void setUp() {
        aUnyu = saveCompany("A運輸", CompanyType.INTERNAL);
        bUnso = saveCompany("B運送", CompanyType.EXTERNAL);

        yamada = new Customer();
        yamada.setName("山田建設");
        yamada = customerRepository.save(yamada);
    }

    @Test
    void 同じ運送会社と車格の行が2つあるとエラーになる() {
        List<DispatchLine> lines = List.of(
                line(aUnyu, VehicleSize.TEN_TON, 3),
                line(bUnso, VehicleSize.TEN_TON, 2),   // 会社が違うのでOK
                line(aUnyu, VehicleSize.TEN_TON, 1));  // 1行目と同じ → エラー

        Map<Integer, String> errors = service.findDuplicateLines(lines);

        assertEquals(1, errors.size());
        assertTrue(errors.containsKey(2));
        assertEquals("「A運輸」の「" + VehicleSize.TEN_TON.getLabel() + "」が2行あります。1行にまとめてください",
                errors.get(2));
    }

    @Test
    void 複数行の入力が1行ずつ保存され_一覧の合計に出る() {
        LocalDate date = LocalDate.of(2026, 11, 2);
        int count = service.register(form(date,
                line(aUnyu, VehicleSize.TEN_TON, 3),
                line(bUnso, VehicleSize.EIGHT_TON, 2)));

        assertEquals(2, count);

        DailyDispatches daily = service.findByDate(date);
        assertEquals(2, daily.getDispatches().size());
        assertEquals(5, daily.getGrandTotal());
        assertEquals(Integer.valueOf(3), daily.getSizeTotals().get(VehicleSize.TEN_TON));
    }

    @Test
    void 年別まとめのお客さん別で_お客さんごとに台数が出る() {
        service.register(form(LocalDate.of(2026, 11, 2),
                line(aUnyu, VehicleSize.TEN_TON, 3),
                line(bUnso, VehicleSize.EIGHT_TON, 2)));

        YearlySummary summary = service.yearlySummary(2026, "customer");

        assertEquals("customer", summary.getView());
        assertEquals(1, summary.getColumns().size());
        SummaryColumn column = summary.getColumns().get(0);
        assertEquals("山田建設", column.getLabel());
        assertEquals(5L, summary.count(11, column));
        assertEquals(5L, summary.yearTotal());
    }

    @Test
    void 年別まとめの表示の指定がおかしいときは運送会社別になる() {
        assertEquals("company", service.yearlySummary(2026, "abc").getView());
        assertEquals("company", service.yearlySummary(2026, null).getView());
    }

    // ===== テスト用のデータを作る =====

    private Company saveCompany(String name, CompanyType type) {
        Company c = new Company();
        c.setName(name);
        c.setType(type);
        return companyRepository.save(c);
    }

    private DispatchLine line(Company company, VehicleSize size, int quantity) {
        DispatchLine line = new DispatchLine();
        line.setCompany(company);
        line.setVehicleSize(size);
        line.setQuantity(quantity);
        return line;
    }

    private DispatchForm form(LocalDate date, DispatchLine... lines) {
        DispatchForm form = new DispatchForm();
        form.setDispatchDate(date);
        form.setShift(Shift.DAY);
        form.setCustomer(yamada);
        form.setDestination("テスト現場");
        form.setLines(List.of(lines));
        return form;
    }
}
