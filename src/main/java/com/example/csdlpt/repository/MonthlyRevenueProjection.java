package com.example.csdlpt.repository;

import java.math.BigDecimal;

public interface MonthlyRevenueProjection {
    Integer getMonth();

    BigDecimal getRevenue();
}
