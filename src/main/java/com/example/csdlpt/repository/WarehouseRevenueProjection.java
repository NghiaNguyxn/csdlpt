package com.example.csdlpt.repository;

import java.math.BigDecimal;

public interface WarehouseRevenueProjection {
    Integer getWarehouseId();

    BigDecimal getRevenue();
}
