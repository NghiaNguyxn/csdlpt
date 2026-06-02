package com.example.csdlpt.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.example.csdlpt.context.SiteContextHolder;
import com.example.csdlpt.dto.request.InventoryRequest;
import com.example.csdlpt.dto.response.AvailableSiteResponse;
import com.example.csdlpt.dto.response.InventoryResponse;
import com.example.csdlpt.dto.response.StockResponse;
import com.example.csdlpt.entity.Inventory;
import com.example.csdlpt.entity.InventoryId;
import com.example.csdlpt.entity.ProductBasic;
import com.example.csdlpt.entity.Warehouse;
import com.example.csdlpt.enums.SiteCode;
import com.example.csdlpt.exception.AppException;
import com.example.csdlpt.exception.ErrorCode;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class InventoryService {

    SiteRoutingService siteRoutingService;
    InventoryTransactionService inventoryTransactionService;

    public StockResponse getStockBySite(Integer productId, SiteCode siteCode) {
        if (siteCode == null) {
            siteCode = SiteContextHolder.getCurrentSite();
            log.info("Thực thi getInventoryBySite tại Local Site: {}", siteCode);
        }

        try {
            List<Warehouse> warehouses = siteRoutingService.findAllWareHouseBySite(siteCode);
            ProductBasic product = siteRoutingService.findProductBySite(productId, siteCode);
            var inventoryRepo = siteRoutingService.getInventoryRepository(siteCode);

            Integer totalQuantity = warehouses.stream()
                    .map(warehouse -> {
                        InventoryId inventoryId = InventoryId.builder()
                                .warehouseId(warehouse.getId())
                                .productId(productId)
                                .build();

                        Inventory inventory = inventoryRepo.findById(inventoryId)
                                .orElseGet(() -> Inventory.builder()
                                        .id(inventoryId)
                                        .product(product)
                                        .warehouse(warehouse)
                                        .quantity(0)
                                        .build());

                        return inventory.getQuantity();
                    })
                    .reduce(0, Integer::sum, Integer::sum);

            return StockResponse.builder()
                    .productId(productId)
                    .quantity(totalQuantity)
                    .siteCode(siteCode.name())
                    .build();
        } catch (AppException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new AppException(ErrorCode.SITE_CONNECTION_ERROR,
                    "Site " + siteCode.name()
                            + " đang không hoạt động hoặc không thể truy vấn tồn kho");
        }
    }

    public StockResponse getGlobalStock(Integer productId) {
        SiteCode localSiteCode = SiteContextHolder.getCurrentSite();
        log.info("Thực thi getGlobalStock tại Local Site: {}", localSiteCode);

        int totalQuantity = 0;
        for (SiteCode site : SiteCode.values()) {
            totalQuantity += getSafeStock(productId, site);
        }

        return StockResponse.builder()
                .productId(productId)
                .quantity(totalQuantity)
                .siteCode("GLOBAL")
                .build();
    }

    public List<AvailableSiteResponse> findSiteWithEnoughStock(Integer productId, Integer quantity) {
        List<AvailableSiteResponse> availableSite = new ArrayList<>();

        for (SiteCode site : SiteCode.values()) {
            int stock = getSafeStock(productId, site);
            if (stock >= quantity) {
                availableSite.add(AvailableSiteResponse.builder()
                        .siteCode(site.name())
                        .siteName(site.getSiteName())
                        .productId(productId)
                        .quantity(stock)
                        .build());
            }
        }

        if (availableSite.isEmpty()) {
            throw new AppException(ErrorCode.INSUFFICIENT_STOCK);
        }

        return availableSite;
    }

    public InventoryResponse addStock(InventoryRequest request) {
        SiteCode localSiteCode = SiteContextHolder.getCurrentSite();
        validateInventoryRequest(request);
        SiteCode targetSiteCode = resolveWarehouseOwnerSite(request.getWarehouseId(), localSiteCode);
        log.info("Thực thi addStock từ Local Site: {} tới site sở hữu kho: {}", localSiteCode, targetSiteCode);

        ProductBasic product = siteRoutingService.findProductBySite(request.getProductId(), targetSiteCode);
        Warehouse warehouse = siteRoutingService.findWarehouseBySite(request.getWarehouseId(), targetSiteCode);

        InventoryId inventoryId = InventoryId.builder()
                .warehouseId(warehouse.getId())
                .productId(product.getId())
                .build();

        return switch (targetSiteCode) {
            case DN -> inventoryTransactionService.addStockAtDanang(
                    inventoryId, product, warehouse, request.getQuantity());
            case HCM -> inventoryTransactionService.addStockAtHcm(
                    inventoryId, product, warehouse, request.getQuantity());
            default -> inventoryTransactionService.addStockAtHanoi(
                    inventoryId, product, warehouse, request.getQuantity());
        };
    }

    public InventoryResponse reduceStock(InventoryRequest request) {
        SiteCode localSiteCode = SiteContextHolder.getCurrentSite();
        validateInventoryRequest(request);
        SiteCode targetSiteCode = resolveWarehouseOwnerSite(request.getWarehouseId(), localSiteCode);
        log.info("Thực thi reduceStock từ Local Site: {} tới site sở hữu kho: {}", localSiteCode, targetSiteCode);

        Warehouse warehouse = siteRoutingService.findWarehouseBySite(request.getWarehouseId(), targetSiteCode);
        ProductBasic product = siteRoutingService.findProductBySite(request.getProductId(), targetSiteCode);

        InventoryId inventoryId = InventoryId.builder()
                .warehouseId(warehouse.getId())
                .productId(product.getId())
                .build();

        return switch (targetSiteCode) {
            case DN -> inventoryTransactionService.reduceStockAtDanang(
                    inventoryId, request.getQuantity());
            case HCM -> inventoryTransactionService.reduceStockAtHcm(
                    inventoryId, request.getQuantity());
            default -> inventoryTransactionService.reduceStockAtHanoi(
                    inventoryId, request.getQuantity());
        };
    }

    private void validateInventoryRequest(InventoryRequest request) {
        if (request.getProductId() == null || request.getWarehouseId() == null
                || request.getQuantity() == null || request.getQuantity() <= 0) {
            throw new AppException(ErrorCode.INVALID_KEY, "Thông tin tồn kho không hợp lệ");
        }
    }

    private SiteCode resolveWarehouseOwnerSite(Integer warehouseId, SiteCode preferredMetadataSite) {
        SiteCode metadataSite = preferredMetadataSite == null ? SiteCode.HN : preferredMetadataSite;
        Warehouse warehouseMetadata = siteRoutingService.findWarehouseBySite(warehouseId, metadataSite);
        if (warehouseMetadata.getSite() == null || warehouseMetadata.getSite().getId() == null) {
            throw new AppException(ErrorCode.INVALID_KEY,
                    "Kho không có thông tin site sở hữu nên không thể định tuyến cập nhật tồn kho");
        }

        return switch (warehouseMetadata.getSite().getId()) {
            case 2 -> SiteCode.DN;
            case 3 -> SiteCode.HCM;
            case 1 -> SiteCode.HN;
            default -> throw new AppException(ErrorCode.INVALID_KEY,
                    "siteId sở hữu kho không hợp lệ: " + warehouseMetadata.getSite().getId());
        };
    }

    private Integer getSafeStock(Integer productId, SiteCode siteCode) {
        try {
            return getStockBySite(productId, siteCode).getQuantity();
        } catch (AppException e) {
            log.warn("Không thể lấy tồn kho tại site {}, productId={}: {}", siteCode, productId, e.getMessage());
            return 0;
        } catch (RuntimeException e) {
            log.warn("Không thể kết nối hoặc truy vấn tồn kho tại site {}, productId={}. Tạm tính tồn kho site này là 0. Lý do: {}",
                    siteCode, productId, e.getMessage());
            return 0;
        }
    }
}
