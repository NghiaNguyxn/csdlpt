package com.example.csdlpt.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.NoRepositoryBean;

import com.example.csdlpt.entity.TransactionParticipantLog;
import com.example.csdlpt.enums.TransactionStatus;

@NoRepositoryBean
public interface TransactionParticipantLogRepository extends JpaRepository<TransactionParticipantLog, Integer> {

    Optional<TransactionParticipantLog> findFirstByTransactionIdAndSiteCodeAndWarehouseIdAndProductIdAndStatus(
            String transactionId,
            String siteCode,
            Integer warehouseId,
            Integer productId,
            TransactionStatus status);

    boolean existsByTransactionIdAndSiteCodeAndWarehouseIdAndProductIdAndStatus(
            String transactionId,
            String siteCode,
            Integer warehouseId,
            Integer productId,
            TransactionStatus status);
}
