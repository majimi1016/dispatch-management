package com.example.dispatch;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import static com.example.dispatch.BusinessCalendarTest.assertDecimal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

// 実際にデータベースへデータを入れて、保証との比較が正しく計算されるかのテスト
// (テスト用のメモリ上のデータベースを使い、テストが終わるたびに元に戻す)
@SpringBootTest
@Transactional
class GuaranteeCompareServiceTest {

    private static final YearMonth NOV_2026 = YearMonth.of(2026, 11);
    private static final LocalDate NOV_15 = LocalDate.of(2026, 11, 15);

    @Autowired
    private GuaranteeCompareService service;
    @Autowired
    private CompanyRepository companyRepository;
    @Autowired
    private GuaranteeRepository guaranteeRepository;
    @Autowired
    private DispatchRepository dispatchRepository;

    private Company aUnyu;   // 社内
    private Company bUnso;   // 社外
    private Company cShoji;  // 社外(保証なし)

    @BeforeEach
    void setUp() {
        aUnyu = saveCompany("A運輸", CompanyType.INTERNAL);
        bUnso = saveCompany("B運送", CompanyType.EXTERNAL);
        cShoji = saveCompany("C商事", CompanyType.EXTERNAL);

        // 保証:A運輸 中型2台×20日=40台、B運送 大型5台×20日=100台
        saveGuarantee(aUnyu, 20, null, 2);
        saveGuarantee(bUnso, 20, 5, null);

        // 実績:A運輸 中型10台、B運送 大型3台+4台(昼と夜)、C商事 大型2台
        saveDispatch(aUnyu, VehicleSize.EIGHT_TON, 10, LocalDate.of(2026, 11, 5), Shift.DAY);
        saveDispatch(bUnso, VehicleSize.TEN_TON, 3, LocalDate.of(2026, 11, 2), Shift.DAY);
        saveDispatch(bUnso, VehicleSize.TEN_TON, 4, LocalDate.of(2026, 11, 3), Shift.NIGHT);
        saveDispatch(cShoji, VehicleSize.TEN_TON, 2, LocalDate.of(2026, 11, 4), Shift.DAY);
        // 別の月の配達は数えない
        saveDispatch(bUnso, VehicleSize.TEN_TON, 50, LocalDate.of(2026, 10, 30), Shift.DAY);
    }

    @Test
    void 保証台数と実績を運送会社と車格ごとに比べる() {
        GuaranteeComparison result = service.compare(NOV_2026, NOV_15);

        assertDecimal("23", result.getTotalDays());
        assertDecimal("11", result.getElapsedDays());
        assertEquals(2, result.getRows().size());

        // 社内 → 社外の順に並ぶ
        GuaranteeComparison.Row a = result.getRows().get(0);
        assertEquals("A運輸", a.getCompany().getName());
        assertEquals(VehicleSize.EIGHT_TON, a.getSize());
        assertEquals(40, a.getGuaranteed());
        assertEquals(10L, a.getActual());

        GuaranteeComparison.Row b = result.getRows().get(1);
        assertEquals("B運送", b.getCompany().getName());
        assertEquals(100, b.getGuaranteed());
        assertEquals(7L, b.getActual());   // 昼と夜を合わせる。10月の50台は入らない
        assertEquals(-93L, b.getDiff());
    }

    @Test
    void 保証のない運送会社の実績は別の表に出る() {
        GuaranteeComparison result = service.compare(NOV_2026, NOV_15);

        assertEquals(1, result.getExtraRows().size());
        assertEquals("C商事", result.getExtraRows().get(0).getCompany().getName());
        assertEquals(2L, result.getExtraRows().get(0).getActual());
    }

    @Test
    void 営業日数を手で直すと_今日までの日数も割合で変わる() {
        service.saveBusinessDays(NOV_2026, new BigDecimal("22"));

        GuaranteeComparison result = service.compare(NOV_2026, NOV_15);

        assertDecimal("22", result.getTotalDays());
        assertDecimal("10.5", result.getElapsedDays()); // 11 × 22 ÷ 23 = 10.52… → 10.5
    }

    @Test
    void 営業日数を空で保存すると_自動計算に戻る() {
        service.saveBusinessDays(NOV_2026, new BigDecimal("22"));
        service.saveBusinessDays(NOV_2026, null);

        assertDecimal("23", service.compare(NOV_2026, NOV_15).getTotalDays());
    }

    @Test
    void 営業日数が31を超えるとエラー() {
        assertThrows(IllegalArgumentException.class,
                () -> service.saveBusinessDays(NOV_2026, new BigDecimal("32")));
    }

    @Test
    void 終わった月は今日までの日数が営業日数と同じ() {
        GuaranteeComparison result = service.compare(NOV_2026, LocalDate.of(2026, 12, 10));

        assertDecimal("23", result.getElapsedDays());
        assertDecimal("0", result.getRemainingDays());
    }

    // ===== テスト用のデータを作る =====

    private Company saveCompany(String name, CompanyType type) {
        Company c = new Company();
        c.setName(name);
        c.setType(type);
        return companyRepository.save(c);
    }

    private void saveGuarantee(Company company, int days, Integer tenTon, Integer eightTon) {
        Guarantee g = new Guarantee();
        g.setTargetMonth(NOV_2026.toString());
        g.setCompany(company);
        g.setGuaranteedDays(days);
        g.setTenTon(tenTon);
        g.setEightTon(eightTon);
        guaranteeRepository.save(g);
    }

    private void saveDispatch(Company company, VehicleSize size, int quantity, LocalDate date, Shift shift) {
        Dispatch d = new Dispatch();
        d.setDispatchDate(date);
        d.setShift(shift);
        d.setCompany(company);
        d.setVehicleSize(size);
        d.setQuantity(quantity);
        d.setDestination("テスト現場");
        dispatchRepository.save(d);
    }
}
