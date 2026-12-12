package com.zepto.order.repository;

import com.zepto.order.entity.Order;
import com.zepto.order.entity.OrderStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persistence for {@link Order}. */
public interface OrderRepository extends JpaRepository<Order, Long> {

  /**
   * Finds an order of a given customer, with its items.
   *
   * @param id order id
   * @param userId owner
   * @return the order, if it exists and belongs to the user
   */
  @EntityGraph(attributePaths = "items")
  Optional<Order> findByIdAndUserId(Long id, Long userId);

  /**
   * Finds an order with its items.
   *
   * @param id order id
   * @return the order, if any
   */
  @EntityGraph(attributePaths = "items")
  Optional<Order> findWithItemsById(Long id);

  /**
   * Lists a customer's orders.
   *
   * @param userId owner
   * @param pageable page request
   * @return one page of orders
   */
  Page<Order> findByUserId(Long userId, Pageable pageable);

  /**
   * Lists orders, optionally by status.
   *
   * @param status status filter, or {@code null}
   * @param pageable page request
   * @return one page of orders
   */
  @Query("select o from Order o where (:status is null or o.status = :status)")
  Page<Order> search(@Param("status") OrderStatus status, Pageable pageable);

  /**
   * Lists orders that contain at least one product of a vendor.
   *
   * @param vendorId vendor id
   * @param status status filter, or {@code null}
   * @param pageable page request
   * @return one page of orders
   */
  @Query(
      value =
          """
          select o from Order o
          where exists (select 1 from OrderItem i where i.order = o and i.vendorId = :vendorId)
            and (:status is null or o.status = :status)
          """,
      countQuery =
          """
          select count(o) from Order o
          where exists (select 1 from OrderItem i where i.order = o and i.vendorId = :vendorId)
            and (:status is null or o.status = :status)
          """)
  Page<Order> findForVendor(
      @Param("vendorId") Long vendorId, @Param("status") OrderStatus status, Pageable pageable);

  /**
   * Tells whether an order contains a product of a vendor.
   *
   * @param orderId order id
   * @param vendorId vendor id
   * @return {@code true} if it does
   */
  @Query(
      "select count(i) > 0 from OrderItem i where i.order.id = :orderId and i.vendorId = :vendorId")
  boolean containsVendor(@Param("orderId") Long orderId, @Param("vendorId") Long vendorId);

  /**
   * Finds ids of unpaid orders whose payment deadline has passed.
   *
   * @param status {@link OrderStatus#PENDING_PAYMENT}
   * @param cutoff current time
   * @param pageable batch size
   * @return order ids
   */
  @Query("select o.id from Order o where o.status = :status and o.paymentDueAt < :cutoff")
  List<Long> findExpiredIds(
      @Param("status") OrderStatus status, @Param("cutoff") Instant cutoff, Pageable pageable);
}
