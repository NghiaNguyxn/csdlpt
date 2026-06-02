package com.example.csdlpt.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.csdlpt.dto.response.InventoryResponse;
import com.example.csdlpt.entity.Inventory;
import com.example.csdlpt.entity.InventoryId;
import com.example.csdlpt.entity.ProductBasic;
import com.example.csdlpt.entity.TransactionParticipantLog;
import com.example.csdlpt.entity.Warehouse;
import com.example.csdlpt.enums.TransactionStatus;
import com.example.csdlpt.exception.AppException;
import com.example.csdlpt.exception.ErrorCode;
import com.example.csdlpt.mapper.InventoryMapper;
import com.example.csdlpt.repository.InventoryLockingRepository;
import com.example.csdlpt.repository.TransactionParticipantLogRepository;
import com.example.csdlpt.repository.site_dn.DanangInventoryRepository;
import com.example.csdlpt.repository.site_dn.DanangTransactionParticipantLogRepository;
import com.example.csdlpt.repository.site_hcm.HcmInventoryRepository;
import com.example.csdlpt.repository.site_hcm.HcmTransactionParticipantLogRepository;
import com.example.csdlpt.repository.site_hn.HanoiInventoryRepository;
import com.example.csdlpt.repository.site_hn.HanoiTransactionParticipantLogRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class InventoryTransactionService {

    HanoiInventoryRepository hanoiInventoryRepository;
    DanangInventoryRepository danangInventoryRepository;
    HcmInventoryRepository hcmInventoryRepository;
    HanoiTransactionParticipantLogRepository hanoiParticipantLogRepository;
    DanangTransactionParticipantLogRepository danangParticipantLogRepository;
    HcmTransactionParticipantLogRepository hcmParticipantLogRepository;
    InventoryMapper inventoryMapper;

    @NonFinal
    @PersistenceContext(unitName = "hanoi")
    EntityManager hanoiEntityManager;

    @NonFinal
    @PersistenceContext(unitName = "danang")
    EntityManager danangEntityManager;

    @NonFinal
    @PersistenceContext(unitName = "hcm")
    EntityManager hcmEntityManager;

    @Transactional("hanoiTransactionManager")
    public InventoryResponse addStockAtHanoi(
            InventoryId inventoryId,
            ProductBasic product,
            Warehouse warehouse,
            Integer quantity) {
        return addStockWithLock("HN", hanoiInventoryRepository, inventoryId, product, warehouse, quantity);
    }

    @Transactional("danangTransactionManager")
    public InventoryResponse addStockAtDanang(
            InventoryId inventoryId,
            ProductBasic product,
            Warehouse warehouse,
            Integer quantity) {
        return addStockWithLock("DN", danangInventoryRepository, inventoryId, product, warehouse, quantity);
    }

    @Transactional("hcmTransactionManager")
    public InventoryResponse addStockAtHcm(
            InventoryId inventoryId,
            ProductBasic product,
            Warehouse warehouse,
            Integer quantity) {
        return addStockWithLock("HCM", hcmInventoryRepository, inventoryId, product, warehouse, quantity);
    }

    @Transactional("hanoiTransactionManager")
    public InventoryResponse reduceStockAtHanoi(InventoryId inventoryId, Integer quantity) {
        return reduceStockWithLock("HN", hanoiInventoryRepository, inventoryId, quantity);
    }

    @Transactional("danangTransactionManager")
    public InventoryResponse reduceStockAtDanang(InventoryId inventoryId, Integer quantity) {
        return reduceStockWithLock("DN", danangInventoryRepository, inventoryId, quantity);
    }

    @Transactional("hcmTransactionManager")
    public InventoryResponse reduceStockAtHcm(InventoryId inventoryId, Integer quantity) {
        return reduceStockWithLock("HCM", hcmInventoryRepository, inventoryId, quantity);
    }

    @Transactional("hanoiTransactionManager")
    public Integer tryPrepareReservationAtHanoi(String transactionId, InventoryId inventoryId, Integer maxQuantity) {
        return tryPrepareReservationWithAtomicSql(
                "HN", hanoiEntityManager, hanoiParticipantLogRepository, transactionId, inventoryId, maxQuantity);
    }

    @Transactional("danangTransactionManager")
    public Integer tryPrepareReservationAtDanang(String transactionId, InventoryId inventoryId, Integer maxQuantity) {
        return tryPrepareReservationWithAtomicSql(
                "DN", danangEntityManager, danangParticipantLogRepository, transactionId, inventoryId, maxQuantity);
    }

    @Transactional("hcmTransactionManager")
    public Integer tryPrepareReservationAtHcm(String transactionId, InventoryId inventoryId, Integer maxQuantity) {
        return tryPrepareReservationWithAtomicSql(
                "HCM", hcmEntityManager, hcmParticipantLogRepository, transactionId, inventoryId, maxQuantity);
    }

    @Transactional("hanoiTransactionManager")
    public void commitReservationAtHanoi(String transactionId, InventoryId inventoryId, Integer quantity) {
        commitReservationWithLock(
                "HN", hanoiInventoryRepository, hanoiParticipantLogRepository, transactionId, inventoryId, quantity);
    }

    @Transactional("danangTransactionManager")
    public void commitReservationAtDanang(String transactionId, InventoryId inventoryId, Integer quantity) {
        commitReservationWithLock(
                "DN", danangInventoryRepository, danangParticipantLogRepository, transactionId, inventoryId, quantity);
    }

    @Transactional("hcmTransactionManager")
    public void commitReservationAtHcm(String transactionId, InventoryId inventoryId, Integer quantity) {
        commitReservationWithLock(
                "HCM", hcmInventoryRepository, hcmParticipantLogRepository, transactionId, inventoryId, quantity);
    }

    @Transactional("hanoiTransactionManager")
    public void abortReservationAtHanoi(String transactionId, InventoryId inventoryId, Integer quantity) {
        abortReservationWithLock(
                "HN", hanoiInventoryRepository, hanoiParticipantLogRepository, transactionId, inventoryId, quantity);
    }

    @Transactional("danangTransactionManager")
    public void abortReservationAtDanang(String transactionId, InventoryId inventoryId, Integer quantity) {
        abortReservationWithLock(
                "DN", danangInventoryRepository, danangParticipantLogRepository, transactionId, inventoryId, quantity);
    }

    @Transactional("hcmTransactionManager")
    public void abortReservationAtHcm(String transactionId, InventoryId inventoryId, Integer quantity) {
        abortReservationWithLock(
                "HCM", hcmInventoryRepository, hcmParticipantLogRepository, transactionId, inventoryId, quantity);
    }

    @Transactional("hanoiTransactionManager")
    public void voteNoAtHanoi(String transactionId, InventoryId inventoryId, Integer quantity, String message) {
        saveParticipantLog("HN", hanoiParticipantLogRepository, transactionId, inventoryId, quantity,
                TransactionStatus.ABORTED, message);
    }

    @Transactional("danangTransactionManager")
    public void voteNoAtDanang(String transactionId, InventoryId inventoryId, Integer quantity, String message) {
        saveParticipantLog("DN", danangParticipantLogRepository, transactionId, inventoryId, quantity,
                TransactionStatus.ABORTED, message);
    }

    @Transactional("hcmTransactionManager")
    public void voteNoAtHcm(String transactionId, InventoryId inventoryId, Integer quantity, String message) {
        saveParticipantLog("HCM", hcmParticipantLogRepository, transactionId, inventoryId, quantity,
                TransactionStatus.ABORTED, message);
    }

    private InventoryResponse addStockWithLock(
            String site,
            InventoryLockingRepository repository,
            InventoryId inventoryId,
            ProductBasic product,
            Warehouse warehouse,
            Integer quantity) {

        log.info("{} cần khóa cho addStock với id: {}", site, inventoryId);

        Inventory inventory = repository.findByIdForUpdate(inventoryId)
                .orElseGet(() -> Inventory.builder()
                        .id(inventoryId)
                        .product(product)
                        .warehouse(warehouse)
                        .quantity(0)
                        .reservedQuantity(0)
                        .build());

        inventory.setQuantity(inventory.getQuantity() + quantity);

        Inventory saved = repository.save(inventory);
        log.info("{} addStock thành công, nhả khóa với id: {}", site, inventoryId);

        return inventoryMapper.toResponse(saved);
    }

    private InventoryResponse reduceStockWithLock(
            String site,
            InventoryLockingRepository repository,
            InventoryId inventoryId,
            Integer quantity) {

        log.info("{} cần khóa cho reduceStock với id: {}", site, inventoryId);

        Inventory inventory = repository.findByIdForUpdate(inventoryId)
                .orElseThrow(() -> new AppException(ErrorCode.INSUFFICIENT_STOCK,
                        "Không tìm thấy tồn kho tại site " + site
                                + ": warehouseId=" + inventoryId.getWarehouseId()
                                + ", productId=" + inventoryId.getProductId()
                                + ". Không thể trừ hàng."));

        if (inventory.getQuantity() < quantity) {
            throw new AppException(ErrorCode.INSUFFICIENT_STOCK,
                    "Không đủ tồn kho khả dụng tại site " + site
                            + ": warehouseId=" + inventoryId.getWarehouseId()
                            + ", productId=" + inventoryId.getProductId()
                            + ", số lượng cần trừ=" + quantity
                            + ", số lượng khả dụng=" + inventory.getQuantity() + ".");
        }

        inventory.setQuantity(inventory.getQuantity() - quantity);

        Inventory saved = repository.save(inventory);
        log.info("{} reduceStock thành công, nhả khóa với id: {}", site, inventoryId);

        return inventoryMapper.toResponse(saved);
    }

    private Integer tryPrepareReservationWithAtomicSql(
            String site,
            EntityManager entityManager,
            TransactionParticipantLogRepository logRepository,
            String transactionId,
            InventoryId inventoryId,
            Integer maxQuantity) {

        if (maxQuantity == null || maxQuantity <= 0) {
            return 0;
        }

        log.info("{} cần khóa cho 2PC PREPARE với native SQL, transactionId={}, warehouseId={}, productId={}, maxQuantity={}",
                site, transactionId, inventoryId.getWarehouseId(), inventoryId.getProductId(), maxQuantity);

        Integer reservedQuantity = tryReserveAvailableQuantity(entityManager, inventoryId, maxQuantity);
        if (reservedQuantity == null || reservedQuantity <= 0) {
            return 0;
        }

        saveParticipantLog(site, logRepository, transactionId, inventoryId, reservedQuantity,
                TransactionStatus.PREPARED, "Vote YES");
        log.info("{} 2PC PREPARE thành công, transactionId={}, warehouseId={}, productId={}, reservedQuantity={}",
                site, transactionId, inventoryId.getWarehouseId(), inventoryId.getProductId(), reservedQuantity);

        return reservedQuantity;
    }

    private Integer tryReserveAvailableQuantity(
            EntityManager entityManager,
            InventoryId inventoryId,
            Integer maxQuantity) {
        Number reservedQuantity = (Number) entityManager.createNativeQuery("""
                WITH locked_inventory AS (
                    SELECT warehouse_id, product_id, LEAST(quantity, :maxQuantity) AS reserve_quantity
                    FROM inventory
                    WHERE warehouse_id = :warehouseId
                      AND product_id = :productId
                      AND quantity > 0
                    FOR UPDATE
                ),
                updated_inventory AS (
                    UPDATE inventory i
                    SET quantity = i.quantity - locked_inventory.reserve_quantity,
                        reserved_quantity = i.reserved_quantity + locked_inventory.reserve_quantity
                    FROM locked_inventory
                    WHERE i.warehouse_id = locked_inventory.warehouse_id
                      AND i.product_id = locked_inventory.product_id
                    RETURNING locked_inventory.reserve_quantity
                )
                SELECT COALESCE((SELECT reserve_quantity FROM updated_inventory), 0)
                """)
                .setParameter("warehouseId", inventoryId.getWarehouseId())
                .setParameter("productId", inventoryId.getProductId())
                .setParameter("maxQuantity", maxQuantity)
                .getSingleResult();
        return reservedQuantity == null ? 0 : reservedQuantity.intValue();
    }

    private void commitReservationWithLock(
            String site,
            InventoryLockingRepository inventoryRepository,
            TransactionParticipantLogRepository logRepository,
            String transactionId,
            InventoryId inventoryId,
            Integer quantity) {

        log.info("{} cần khóa cho 2PC COMMIT, transactionId={}, warehouseId={}, productId={}",
                site, transactionId, inventoryId.getWarehouseId(), inventoryId.getProductId());

        if (hasParticipantStatus(site, logRepository, transactionId, inventoryId, TransactionStatus.COMMITTED)) {
            log.info("{} bỏ qua COMMIT vì participant đã COMMITTED, transactionId={}, warehouseId={}, productId={}",
                    site, transactionId, inventoryId.getWarehouseId(), inventoryId.getProductId());
            return;
        }

        TransactionParticipantLog preparedLog = findPreparedParticipantLog(
                site, logRepository, transactionId, inventoryId, quantity, TransactionStatus.COMMITTED);

        Inventory inventory = inventoryRepository.findByIdForUpdate(inventoryId)
                .orElseThrow(() -> new AppException(ErrorCode.INSUFFICIENT_STOCK,
                        "Không tìm thấy tồn kho tại site " + site
                                + " khi áp dụng Global COMMIT: transactionId=" + transactionId
                                + ", warehouseId=" + inventoryId.getWarehouseId()
                                + ", productId=" + inventoryId.getProductId() + "."));

        if (getReservedQuantity(inventory) < preparedLog.getQuantity()) {
            throw new AppException(ErrorCode.INCONSISTENT_RESERVED_STOCK,
                    "Không thể áp dụng Global COMMIT vì reserved_quantity không đủ tại site " + site
                            + ": transactionId=" + transactionId
                            + ", warehouseId=" + inventoryId.getWarehouseId()
                            + ", productId=" + inventoryId.getProductId()
                            + ", số lượng cần commit=" + preparedLog.getQuantity()
                            + ", reserved_quantity hiện tại=" + getReservedQuantity(inventory) + ".");
        }

        inventory.setReservedQuantity(getReservedQuantity(inventory) - preparedLog.getQuantity());
        inventoryRepository.save(inventory);

        preparedLog.setStatus(TransactionStatus.COMMITTED);
        preparedLog.setMessage("Đã áp dụng Global COMMIT");
        logRepository.save(preparedLog);
        log.info("{} 2PC COMMIT thành công, transactionId={}, warehouseId={}, productId={}, quantity={}",
                site, transactionId, inventoryId.getWarehouseId(), inventoryId.getProductId(), preparedLog.getQuantity());
    }

    private void abortReservationWithLock(
            String site,
            InventoryLockingRepository inventoryRepository,
            TransactionParticipantLogRepository logRepository,
            String transactionId,
            InventoryId inventoryId,
            Integer quantity) {

        log.info("{} cần khóa cho 2PC ABORT, transactionId={}, warehouseId={}, productId={}",
                site, transactionId, inventoryId.getWarehouseId(), inventoryId.getProductId());

        if (hasParticipantStatus(site, logRepository, transactionId, inventoryId, TransactionStatus.ABORTED)) {
            log.info("{} bỏ qua ABORT vì participant đã ABORTED, transactionId={}, warehouseId={}, productId={}",
                    site, transactionId, inventoryId.getWarehouseId(), inventoryId.getProductId());
            return;
        }

        TransactionParticipantLog preparedLog = findPreparedParticipantLog(
                site, logRepository, transactionId, inventoryId, quantity, TransactionStatus.ABORTED);

        Inventory inventory = inventoryRepository.findByIdForUpdate(inventoryId)
                .orElseThrow(() -> new AppException(ErrorCode.INSUFFICIENT_STOCK,
                        "Không tìm thấy tồn kho tại site " + site
                                + " khi áp dụng Global ABORT: transactionId=" + transactionId
                                + ", warehouseId=" + inventoryId.getWarehouseId()
                                + ", productId=" + inventoryId.getProductId() + "."));

        if (getReservedQuantity(inventory) < preparedLog.getQuantity()) {
            throw new AppException(ErrorCode.INCONSISTENT_RESERVED_STOCK,
                    "Không thể áp dụng Global ABORT vì reserved_quantity không đủ tại site " + site
                            + ": transactionId=" + transactionId
                            + ", warehouseId=" + inventoryId.getWarehouseId()
                            + ", productId=" + inventoryId.getProductId()
                            + ", số lượng cần hoàn tác=" + preparedLog.getQuantity()
                            + ", reserved_quantity hiện tại=" + getReservedQuantity(inventory) + ".");
        }

        inventory.setReservedQuantity(getReservedQuantity(inventory) - preparedLog.getQuantity());
        inventory.setQuantity(inventory.getQuantity() + preparedLog.getQuantity());
        inventoryRepository.save(inventory);

        preparedLog.setStatus(TransactionStatus.ABORTED);
        preparedLog.setMessage("Đã áp dụng Global ABORT");
        logRepository.save(preparedLog);
        log.info("{} 2PC ABORT thành công, transactionId={}, warehouseId={}, productId={}, quantity={}",
                site, transactionId, inventoryId.getWarehouseId(), inventoryId.getProductId(), preparedLog.getQuantity());
    }

    private void saveParticipantLog(
            String site,
            TransactionParticipantLogRepository logRepository,
            String transactionId,
            InventoryId inventoryId,
            Integer quantity,
            TransactionStatus status,
            String message) {
        logRepository.save(TransactionParticipantLog.builder()
                .transactionId(transactionId)
                .siteCode(site)
                .warehouseId(inventoryId.getWarehouseId())
                .productId(inventoryId.getProductId())
                .quantity(quantity)
                .status(status)
                .message(message)
                .build());
    }

    private TransactionParticipantLog findPreparedParticipantLog(
            String site,
            TransactionParticipantLogRepository logRepository,
            String transactionId,
            InventoryId inventoryId,
            Integer quantity,
            TransactionStatus terminalStatus) {
        return logRepository.findFirstByTransactionIdAndSiteCodeAndWarehouseIdAndProductIdAndStatus(
                        transactionId,
                        site,
                        inventoryId.getWarehouseId(),
                        inventoryId.getProductId(),
                        TransactionStatus.PREPARED)
                .orElseThrow(() -> {
                    if (hasParticipantStatus(site, logRepository, transactionId, inventoryId, terminalStatus)) {
                        return new AppException(ErrorCode.INCONSISTENT_RESERVED_STOCK,
                                "Participant " + site + " đã xử lý " + terminalStatus
                                        + " trước đó, không thể xử lý lại: transactionId=" + transactionId
                                        + ", warehouseId=" + inventoryId.getWarehouseId()
                                        + ", productId=" + inventoryId.getProductId() + ".");
                    }
                    return new AppException(ErrorCode.INCONSISTENT_RESERVED_STOCK,
                            "Không tìm thấy participant log PREPARED để áp dụng " + terminalStatus
                                    + ": site=" + site
                                    + ", transactionId=" + transactionId
                                    + ", warehouseId=" + inventoryId.getWarehouseId()
                                    + ", productId=" + inventoryId.getProductId()
                                    + ", quantity=" + quantity + ".");
                });
    }

    private boolean hasParticipantStatus(
            String site,
            TransactionParticipantLogRepository logRepository,
            String transactionId,
            InventoryId inventoryId,
            TransactionStatus status) {
        return logRepository.existsByTransactionIdAndSiteCodeAndWarehouseIdAndProductIdAndStatus(
                transactionId,
                site,
                inventoryId.getWarehouseId(),
                inventoryId.getProductId(),
                status);
    }

    private Integer getReservedQuantity(Inventory inventory) {
        return inventory.getReservedQuantity() == null ? 0 : inventory.getReservedQuantity();
    }
}
