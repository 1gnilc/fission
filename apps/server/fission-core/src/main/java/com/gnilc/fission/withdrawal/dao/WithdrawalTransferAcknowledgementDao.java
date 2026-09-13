package com.gnilc.fission.withdrawal.dao;

import java.time.Instant;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WithdrawalTransferAcknowledgementDao {
    @Insert("""
            INSERT INTO nv_withdrawal_transfer_acknowledgement
                (transaction_no, withdrawal_id, admin_id, acknowledged_at, reason)
            VALUES (#{transactionNo}, #{withdrawalId}, #{adminId}, #{acknowledgedAt}, #{reason})
            ON DUPLICATE KEY UPDATE transaction_no = transaction_no
            """)
    void recordFirst(
            @Param("transactionNo") String transactionNo,
            @Param("withdrawalId") Long withdrawalId,
            @Param("adminId") Long adminId,
            @Param("acknowledgedAt") Instant acknowledgedAt,
            @Param("reason") String reason);
}
