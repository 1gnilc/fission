package com.gnilc.fission.lottery.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Payments share the schedule; administration and settlement change it exclusively. */
@Component
public class LotteryScheduleLock {
    private final JdbcTemplate jdbc;

    public LotteryScheduleLock(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void acquire() {
        jdbc.queryForObject("SELECT name FROM nv_lottery_lock WHERE name = 'SCHEDULE' FOR UPDATE", String.class);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void acquireShared() {
        jdbc.queryForObject("SELECT name FROM nv_lottery_lock WHERE name = 'SCHEDULE' FOR SHARE", String.class);
    }
}
