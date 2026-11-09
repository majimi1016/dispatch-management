package com.example.dispatch;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface DispatchRepository extends JpaRepository<Dispatch, Long> {

    // 指定した日の配達を、昼→夜、お客さん、運送会社の順に取得  ← 変更
    List<Dispatch> findByDispatchDateOrderByShiftAscCustomerNameAscCompanyNameAscIdAsc(
            LocalDate dispatchDate);

    // ===== 配車表(月別)用 =====
    interface DailyCount {
        LocalDate getDispatchDate();
        Long getCompanyId();
        VehicleSize getVehicleSize();
        Long getTotal();
    }

    @Query("""
            select d.dispatchDate as dispatchDate,
                   d.company.id   as companyId,
                   d.vehicleSize  as vehicleSize,
                   sum(d.quantity) as total
            from Dispatch d
            where d.dispatchDate between :start and :end
              and (:shift is null or d.shift = :shift)
            group by d.dispatchDate, d.company.id, d.vehicleSize
            """)
    List<DailyCount> sumDaily(@Param("start") LocalDate start,
                              @Param("end") LocalDate end,
                              @Param("shift") Shift shift);

    // ===== 年別まとめ用 =====
    interface MonthlyCount {
        Integer getMonthNo();
        Long getCompanyId();
        Long getCustomerId();   // ← 追加
        VehicleSize getVehicleSize();
        Long getItemId();
        Long getTotal();
    }

    @Query("""
            select month(d.dispatchDate) as monthNo,
                   d.company.id          as companyId,
                   d.customer.id         as customerId,
                   d.vehicleSize         as vehicleSize,
                   d.item.id             as itemId,
                   sum(d.quantity)       as total
            from Dispatch d
            where d.dispatchDate between :start and :end
            group by month(d.dispatchDate), d.company.id, d.customer.id, d.vehicleSize, d.item.id
            """)
    List<MonthlyCount> sumMonthly(@Param("start") LocalDate start,
                                  @Param("end") LocalDate end);
}