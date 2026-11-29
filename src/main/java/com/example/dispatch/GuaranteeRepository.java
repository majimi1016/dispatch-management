package com.example.dispatch;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GuaranteeRepository extends JpaRepository<Guarantee, Long> {

    // 指定した月(「2026-11」の形)の保証を全部取る
    List<Guarantee> findByTargetMonth(String targetMonth);
}