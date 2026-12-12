package com.zepto.analytics.repository;

import com.zepto.analytics.dto.StatusCount;
import com.zepto.analytics.dto.TopProduct;
import com.zepto.order.entity.OrderItem;
import com.zepto.order.entity.OrderStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Aggregate queries over orders and order lines. Every method takes the set of statuses that count
 * as revenue and a half-open time range {@code [from, to)} on the order's creation time. A {@code
 * null} vendor id means "all vendors".
 */
public interface SalesAnalyticsRepository extends Repository<OrderItem, Long> {

  /**
   * Totals for the whole marketplace, from order totals (after discounts).
   *
   * @param statuses revenue statuses
   * @param from start, inclusive
   * @param to end, exclusive
   * @return the totals
   */
  @Query(
      "select new com.zepto.analytics.repository.Totals(sum(o.totalAmount), count(o),"
          + " (select sum(oi.quantity) from OrderItem oi where oi.order.status in :statuses"
          + " and oi.order.createdAt >= :from and oi.order.createdAt < :to))"
          + " from Order o where o.status in :statuses and o.createdAt >= :from and o.createdAt < :to")
  Totals platformTotals(
      @Param("statuses") Collection<OrderStatus> statuses,
      @Param("from") Instant from,
      @Param("to") Instant to);

  /**
   * Totals of one vendor's order lines (before order-level discounts).
   *
   * @param vendorId vendor id
   * @param statuses revenue statuses
   * @param from start, inclusive
   * @param to end, exclusive
   * @return the totals
   */
  @Query(
      "select new com.zepto.analytics.repository.Totals(sum(oi.totalPrice), count(distinct o.id),"
          + " sum(oi.quantity)) from OrderItem oi join oi.order o where oi.vendorId = :vendorId"
          + " and o.status in :statuses and o.createdAt >= :from and o.createdAt < :to")
  Totals vendorTotals(
      @Param("vendorId") Long vendorId,
      @Param("statuses") Collection<OrderStatus> statuses,
      @Param("from") Instant from,
      @Param("to") Instant to);

  /**
   * Revenue per UTC day for the marketplace.
   *
   * @param statuses revenue statuses
   * @param from start, inclusive
   * @param to end, exclusive
   * @return one row per day with sales, in date order
   */
  @Query(
      "select new com.zepto.analytics.repository.DailyRow(cast(o.createdAt as LocalDate),"
          + " sum(o.totalAmount), count(o)) from Order o where o.status in :statuses"
          + " and o.createdAt >= :from and o.createdAt < :to"
          + " group by cast(o.createdAt as LocalDate) order by cast(o.createdAt as LocalDate)")
  List<DailyRow> platformDaily(
      @Param("statuses") Collection<OrderStatus> statuses,
      @Param("from") Instant from,
      @Param("to") Instant to);

  /**
   * Revenue per UTC day for one vendor.
   *
   * @param vendorId vendor id
   * @param statuses revenue statuses
   * @param from start, inclusive
   * @param to end, exclusive
   * @return one row per day with sales, in date order
   */
  @Query(
      "select new com.zepto.analytics.repository.DailyRow(cast(o.createdAt as LocalDate),"
          + " sum(oi.totalPrice), count(distinct o.id)) from OrderItem oi join oi.order o"
          + " where oi.vendorId = :vendorId and o.status in :statuses"
          + " and o.createdAt >= :from and o.createdAt < :to"
          + " group by cast(o.createdAt as LocalDate) order by cast(o.createdAt as LocalDate)")
  List<DailyRow> vendorDaily(
      @Param("vendorId") Long vendorId,
      @Param("statuses") Collection<OrderStatus> statuses,
      @Param("from") Instant from,
      @Param("to") Instant to);

  /**
   * Best-selling products by units.
   *
   * @param vendorId vendor filter, or {@code null}
   * @param statuses revenue statuses
   * @param from start, inclusive
   * @param to end, exclusive
   * @param pageable limits the number of rows
   * @return products, best first
   */
  @Query(
      "select new com.zepto.analytics.dto.TopProduct(oi.product.id, max(oi.productName),"
          + " sum(oi.quantity), sum(oi.totalPrice)) from OrderItem oi join oi.order o"
          + " where (:vendorId is null or oi.vendorId = :vendorId) and o.status in :statuses"
          + " and o.createdAt >= :from and o.createdAt < :to"
          + " group by oi.product.id order by sum(oi.quantity) desc, oi.product.id asc")
  List<TopProduct> topProducts(
      @Param("vendorId") Long vendorId,
      @Param("statuses") Collection<OrderStatus> statuses,
      @Param("from") Instant from,
      @Param("to") Instant to,
      Pageable pageable);

  /**
   * Orders placed in the range by their current status.
   *
   * @param vendorId vendor filter, or {@code null}
   * @param from start, inclusive
   * @param to end, exclusive
   * @return counts, by status name
   */
  @Query(
      "select new com.zepto.analytics.dto.StatusCount(o.status, count(o)) from Order o"
          + " where o.createdAt >= :from and o.createdAt < :to and (:vendorId is null or exists"
          + " (select 1 from OrderItem oi where oi.order = o and oi.vendorId = :vendorId))"
          + " group by o.status order by o.status")
  List<StatusCount> ordersByStatus(
      @Param("vendorId") Long vendorId, @Param("from") Instant from, @Param("to") Instant to);
}
