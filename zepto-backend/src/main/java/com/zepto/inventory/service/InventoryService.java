package com.zepto.inventory.service;

import com.zepto.common.web.PageResponse;
import com.zepto.inventory.dto.InventoryResponse;
import com.zepto.inventory.dto.InventoryUpdateRequest;
import com.zepto.inventory.dto.StockLine;
import com.zepto.inventory.entity.InventoryStatus;
import com.zepto.security.AuthenticatedUser;
import java.util.List;
import org.springframework.data.domain.Pageable;

/**
 * Stock management for vendors and administrators, plus the stock movements used by orders.
 *
 * <p>Reservation methods must be called inside the caller's transaction; they lock the affected
 * rows pessimistically (ADR 0004).
 */
public interface InventoryService {

  /**
   * Lists inventory the actor may manage.
   *
   * @param actor current vendor or administrator
   * @param status optional status filter
   * @param pageable page request
   * @return one page of inventory
   */
  PageResponse<InventoryResponse> list(
      AuthenticatedUser actor, InventoryStatus status, Pageable pageable);

  /**
   * Returns the inventory of a product the actor may manage.
   *
   * @param actor current vendor or administrator
   * @param productId product id
   * @return the inventory
   */
  InventoryResponse get(AuthenticatedUser actor, Long productId);

  /**
   * Sets stock after a count.
   *
   * @param actor current vendor or administrator
   * @param productId product id
   * @param request new stock
   * @return the updated inventory
   */
  InventoryResponse update(AuthenticatedUser actor, Long productId, InventoryUpdateRequest request);

  /**
   * Reserves stock for every line, all or nothing.
   *
   * @param lines products and quantities
   * @throws com.zepto.common.exception.InsufficientStockException if any line cannot be reserved;
   *     the caller's transaction then rolls back every reservation
   */
  void reserve(List<StockLine> lines);

  /**
   * Converts reservations into sales after payment.
   *
   * @param lines products and quantities
   */
  void commit(List<StockLine> lines);

  /**
   * Releases reservations of an unpaid order.
   *
   * @param lines products and quantities
   */
  void release(List<StockLine> lines);

  /**
   * Returns sold units to stock after a paid order is cancelled.
   *
   * @param lines products and quantities
   */
  void restock(List<StockLine> lines);
}
