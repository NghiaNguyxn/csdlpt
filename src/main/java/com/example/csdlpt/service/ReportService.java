package com.example.csdlpt.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.example.csdlpt.dto.response.MonthlyRevenueResponse;
import com.example.csdlpt.dto.response.RevenueSummaryResponse;
import com.example.csdlpt.dto.response.SiteRevenueResponse;
import com.example.csdlpt.dto.response.TopSellingResponse;
import com.example.csdlpt.dto.response.TotalRevenueResponse;
import com.example.csdlpt.dto.response.WarehouseRevenueResponse;
import com.example.csdlpt.entity.Warehouse;
import com.example.csdlpt.enums.SiteCode;
import com.example.csdlpt.exception.AppException;
import com.example.csdlpt.exception.ErrorCode;
import com.example.csdlpt.repository.MonthlyRevenueProjection;
import com.example.csdlpt.repository.SiteRevenueProjection;
import com.example.csdlpt.repository.TopSellingProjection;
import com.example.csdlpt.repository.WarehouseRevenueProjection;
import com.example.csdlpt.repository.site_dn.DanangOrderRepository;
import com.example.csdlpt.repository.site_dn.DanangProductRepository;
import com.example.csdlpt.repository.site_dn.DanangWarehouseRepository;
import com.example.csdlpt.repository.site_hcm.HcmOrderRepository;
import com.example.csdlpt.repository.site_hcm.HcmProductRepository;
import com.example.csdlpt.repository.site_hcm.HcmWarehouseRepository;
import com.example.csdlpt.repository.site_hn.HanoiOrderRepository;
import com.example.csdlpt.repository.site_hn.HanoiProductRepository;
import com.example.csdlpt.repository.site_hn.HanoiWarehouseRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ReportService {
    private final HanoiOrderRepository hanoiOrderRepository;
    private final HanoiProductRepository hanoiProductRepository;
    private final HanoiWarehouseRepository hanoiWarehouseRepository;

    private final DanangOrderRepository danangOrderRepository;
    private final DanangProductRepository danangProductRepository;
    private final DanangWarehouseRepository danangWarehouseRepository;

    private final HcmOrderRepository hcmOrderRepository;
    private final HcmProductRepository hcmProductRepository;
    private final HcmWarehouseRepository hcmWarehouseRepository;

    public RevenueSummaryResponse getMonthlyRevenue(Integer year) {
        validateYear(year);
        Map<SiteCode, Map<Integer, BigDecimal>> revenueBySite = new HashMap<>();
        for (SiteCode siteCode : SiteCode.values()) {
            revenueBySite.put(siteCode, monthlyRevenueBySite(siteCode, year));
        }

        List<MonthlyRevenueResponse> details = new ArrayList<>();
        for (int month = 1; month <= 12; month++) {
            for (SiteCode siteCode : SiteCode.values()) {
                BigDecimal revenue = revenueBySite.get(siteCode).getOrDefault(month, BigDecimal.ZERO);
                details.add(MonthlyRevenueResponse.builder()
                        .year(year)
                        .month(month)
                        .siteCode(siteCode.name())
                        .revenue(revenue)
                        .build());
            }
        }
        List<SiteRevenueResponse> siteBreakdown = getRevenueBySite(year);
        BigDecimal total = siteBreakdown.stream().map(SiteRevenueResponse::getRevenue).reduce(BigDecimal.ZERO, BigDecimal::add);
        return RevenueSummaryResponse.builder()
                .year(year)
                .totalRevenue(total)
                .details(details)
                .siteBreakdown(siteBreakdown)
                .build();
    }

    public List<SiteRevenueResponse> getRevenueBySite(Integer year) {
        validateYear(year);
        List<SiteRevenueResponse> result = new ArrayList<>();
        for (SiteCode siteCode : SiteCode.values()) {
            result.add(SiteRevenueResponse.builder()
                    .year(year)
                    .siteCode(siteCode.name())
                    .revenue(siteRevenue(siteCode, year))
                    .build());
        }
        return result;
    }

    public List<WarehouseRevenueResponse> getRevenueByWarehouse(Integer year) {
        validateYear(year);
        Map<Integer, Warehouse> warehouseById = warehouseMetadataById();
        Map<WarehouseRevenueKey, BigDecimal> revenueByWarehouse = new HashMap<>();

        for (SiteCode sourceSite : SiteCode.values()) {
            warehouseRevenue(sourceSite, year)
                    .forEach(revenue -> {
                        Integer warehouseId = revenue.getWarehouseId();
                        Warehouse warehouse = warehouseById.get(warehouseId);
                        WarehouseRevenueKey key = toWarehouseRevenueKey(year, sourceSite, warehouseId, warehouse);
                        revenueByWarehouse.merge(key, safe(revenue.getRevenue()), BigDecimal::add);
                    });
        }

        return revenueByWarehouse.entrySet().stream()
                .sorted(Comparator
                        .comparing((Map.Entry<WarehouseRevenueKey, BigDecimal> entry) -> entry.getKey().siteCode())
                        .thenComparing(entry -> entry.getKey().warehouseId()))
                .map(entry -> WarehouseRevenueResponse.builder()
                        .year(entry.getKey().year())
                        .siteCode(entry.getKey().siteCode())
                        .region(entry.getKey().region())
                        .warehouseId(entry.getKey().warehouseId())
                        .warehouseCode(entry.getKey().warehouseCode())
                        .warehouseName(entry.getKey().warehouseName())
                        .revenue(entry.getValue())
                        .build())
                .toList();
    }

    public TotalRevenueResponse getTotalRevenue(Integer year) {
        List<SiteRevenueResponse> siteBreakdown = getRevenueBySite(year);
        BigDecimal total = siteBreakdown.stream()
                .map(SiteRevenueResponse::getRevenue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return TotalRevenueResponse.builder()
                .year(year)
                .totalRevenue(total)
                .siteBreakdown(siteBreakdown)
                .build();
    }

    public List<TopSellingResponse> getTopSelling(Integer limit) {
        int finalLimit = limit == null || limit <= 0 ? 5 : limit;
        Map<Integer, Long> quantityByProduct = new HashMap<>();
        for (SiteCode siteCode : SiteCode.values()) {
            topSelling(siteCode).forEach(product -> quantityByProduct.merge(
                    product.getProductId(),
                    product.getTotalSold() == null ? 0L : product.getTotalSold(),
                    Long::sum));
        }
        return quantityByProduct.entrySet().stream()
                .sorted(Map.Entry.<Integer, Long>comparingByValue().reversed())
                .limit(finalLimit)
                .map(entry -> TopSellingResponse.builder()
                        .productId(entry.getKey())
                        .productName(findProductName(entry.getKey()))
                        .totalSold(entry.getValue())
                        .build())
                .toList();
    }

    private Map<Integer, BigDecimal> monthlyRevenueBySite(SiteCode siteCode, Integer year) {
        Map<Integer, BigDecimal> revenueByMonth = new HashMap<>();
        monthlyRevenue(siteCode, year).forEach(revenue ->
                revenueByMonth.put(revenue.getMonth(), safe(revenue.getRevenue())));
        return revenueByMonth;
    }

    private List<MonthlyRevenueProjection> monthlyRevenue(SiteCode siteCode, Integer year) {
        return switch (siteCode) {
            case DN -> danangOrderRepository.aggregateMonthlyRevenue(year);
            case HCM -> hcmOrderRepository.aggregateMonthlyRevenue(year);
            default -> hanoiOrderRepository.aggregateMonthlyRevenue(year);
        };
    }

    private BigDecimal siteRevenue(SiteCode siteCode, Integer year) {
        SiteRevenueProjection revenue = switch (siteCode) {
            case DN -> danangOrderRepository.aggregateSiteRevenue(year);
            case HCM -> hcmOrderRepository.aggregateSiteRevenue(year);
            default -> hanoiOrderRepository.aggregateSiteRevenue(year);
        };
        return revenue == null ? BigDecimal.ZERO : safe(revenue.getRevenue());
    }

    private List<WarehouseRevenueProjection> warehouseRevenue(SiteCode siteCode, Integer year) {
        return switch (siteCode) {
            case DN -> danangOrderRepository.aggregateWarehouseRevenue(year);
            case HCM -> hcmOrderRepository.aggregateWarehouseRevenue(year);
            default -> hanoiOrderRepository.aggregateWarehouseRevenue(year);
        };
    }

    private List<TopSellingProjection> topSelling(SiteCode siteCode) {
        return switch (siteCode) {
            case DN -> danangOrderRepository.aggregateTopSelling();
            case HCM -> hcmOrderRepository.aggregateTopSelling();
            default -> hanoiOrderRepository.aggregateTopSelling();
        };
    }

    private Map<Integer, Warehouse> warehouseMetadataById() {
        Map<Integer, Warehouse> warehouseById = new HashMap<>();
        hanoiWarehouseRepository.findAll().forEach(warehouse -> warehouseById.putIfAbsent(warehouse.getId(), warehouse));
        danangWarehouseRepository.findAll().forEach(warehouse -> warehouseById.putIfAbsent(warehouse.getId(), warehouse));
        hcmWarehouseRepository.findAll().forEach(warehouse -> warehouseById.putIfAbsent(warehouse.getId(), warehouse));
        return warehouseById;
    }

    private WarehouseRevenueKey toWarehouseRevenueKey(
            Integer year,
            SiteCode sourceSite,
            Integer warehouseId,
            Warehouse warehouse) {
        if (warehouse == null) {
            return new WarehouseRevenueKey(year, sourceSite.name(), null, warehouseId,
                    "warehouseId=" + warehouseId, "warehouseId=" + warehouseId);
        }
        String warehouseSiteCode = warehouse.getSite() == null || warehouse.getSite().getSiteCode() == null
                ? sourceSite.name()
                : warehouse.getSite().getSiteCode();
        return new WarehouseRevenueKey(year, warehouseSiteCode, warehouse.getRegion(), warehouseId,
                warehouse.getCode(), warehouse.getName());
    }

    private String findProductName(Integer productId) {
        return hanoiProductRepository.findById(productId)
                .or(() -> danangProductRepository.findById(productId))
                .or(() -> hcmProductRepository.findById(productId))
                .map(product -> product.getName())
                .orElse("productId=" + productId);
    }

    private void validateYear(Integer year) {
        int currentYear = LocalDate.now().getYear();
        if (year == null || year < 2000 || year > currentYear + 1) {
            throw new AppException(ErrorCode.INVALID_KEY, "Năm báo cáo không hợp lệ: " + year);
        }
    }

    private BigDecimal safe(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private record WarehouseRevenueKey(
            Integer year,
            String siteCode,
            String region,
            Integer warehouseId,
            String warehouseCode,
            String warehouseName) {
    }
}
