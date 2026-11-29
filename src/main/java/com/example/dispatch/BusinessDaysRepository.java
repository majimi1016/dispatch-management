package com.example.dispatch;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BusinessDaysRepository extends JpaRepository<BusinessDays, Long> {

    // 指定した月(「2026-11」の形)の営業日数を取る(なければ空)
    Optional<BusinessDays> findByTargetMonth(String targetMonth);
}
