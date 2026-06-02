package com.example.csdlpt.repository.site_dn;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.example.csdlpt.entity.Order;
import com.example.csdlpt.enums.OrderStatus;
import com.example.csdlpt.repository.MonthlyRevenueProjection;
import com.example.csdlpt.repository.SiteRevenueProjection;
import com.example.csdlpt.repository.TopSellingProjection;
import com.example.csdlpt.repository.WarehouseRevenueProjection;

@Repository
public interface DanangOrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByStatus(OrderStatus status);

    List<Order> findByCustomer_Id(Long customerId);

    List<Order> findByCustomer_IdAndStatus(Long customerId, OrderStatus status);

    @Query(value = """
            SELECT CAST(EXTRACT(MONTH FROM o.order_date) AS INTEGER) AS month,
                   COALESCE(SUM(od.quantity * od.price), 0) AS revenue
            FROM orders o
            JOIN order_detail od ON o.id = od.order_id
            WHERE o.status = 'COMPLETED'
              AND EXTRACT(YEAR FROM o.order_date) = :year
            GROUP BY CAST(EXTRACT(MONTH FROM o.order_date) AS INTEGER)
            ORDER BY month
            """, nativeQuery = true)
    List<MonthlyRevenueProjection> aggregateMonthlyRevenue(@Param("year") Integer year);
 
    @Query(value = """
            SELECT COALESCE(SUM(od.quantity * od.price), 0) AS revenue
            FROM orders o
            JOIN order_detail od ON o.id = od.order_id
            WHERE o.status = 'COMPLETED'
              AND EXTRACT(YEAR FROM o.order_date) = :year
            """, nativeQuery = true)
    SiteRevenueProjection aggregateSiteRevenue(@Param("year") Integer year);
 
    @Query(value = """
            SELECT od.warehouse_id AS "warehouseId",
                   COALESCE(SUM(od.quantity * od.price), 0) AS revenue
            FROM orders o
            JOIN order_detail od ON o.id = od.order_id
            WHERE o.status = 'COMPLETED'
              AND EXTRACT(YEAR FROM o.order_date) = :year
            GROUP BY od.warehouse_id
            ORDER BY od.warehouse_id
            """, nativeQuery = true)
    List<WarehouseRevenueProjection> aggregateWarehouseRevenue(@Param("year") Integer year);
 
    @Query(value = """
            SELECT od.product_id AS "productId",
                   CAST(COALESCE(SUM(od.quantity), 0) AS BIGINT) AS "totalSold"
            FROM orders o
            JOIN order_detail od ON o.id = od.order_id
            WHERE o.status = 'COMPLETED'
            GROUP BY od.product_id
            ORDER BY "totalSold" DESC
            """, nativeQuery = true)
    List<TopSellingProjection> aggregateTopSelling();
}
