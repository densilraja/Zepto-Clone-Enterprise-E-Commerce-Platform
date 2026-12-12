package com.zepto.inventory.service.impl;

import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.web.PageResponse;
import com.zepto.inventory.dto.InventoryResponse;
import com.zepto.inventory.dto.InventoryUpdateRequest;
import com.zepto.inventory.dto.StockLine;
import com.zepto.inventory.entity.Inventory;
import com.zepto.inventory.entity.InventoryStatus;
import com.zepto.inventory.mapper.InventoryMapper;
import com.zepto.inventory.repository.InventoryRepository;
import com.zepto.inventory.service.InventoryService;
import com.zepto.product.service.ProductService;
import com.zepto.security.AuthenticatedUser;
import com.zepto.vendor.service.VendorService;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Default {@link InventoryService}. */
@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryServiceImpl implements InventoryService {

  /** Counter incremented when a reservation fails for lack of stock. */
  static final String RESERVATION_FAILURES = "zepto.inventory.reservation.failures";

  private final InventoryRepository inventoryRepository;
  private final ProductService productService;
  private final VendorService vendorService;
  private final InventoryMapper inventoryMapper;
  private final MeterRegistry meterRegistry;

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PageResponse<InventoryResponse> list(
      AuthenticatedUser actor, InventoryStatus status, Pageable pageable) {
    Long vendorId = actor.isAdmin() ? null : vendorService.requireActiveVendor(actor.id()).getId();
    return PageResponse.from(
        inventoryRepository.search(vendorId, status, pageable), inventoryMapper::toResponse);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public InventoryResponse get(AuthenticatedUser actor, Long productId) {
    productService.requireManageable(actor, productId);
    return inventoryMapper.toResponse(load(productId));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public InventoryResponse update(
      AuthenticatedUser actor, Long productId, InventoryUpdateRequest request) {
    productService.requireManageable(actor, productId);
    Inventory inventory = lock(List.of(productId)).get(productId);
    inventory.updateStock(
        request.totalQuantity(), request.lowStockThreshold(), request.warehouse().trim());
    log.info(
        "Stock of product {} set to {} by user {}", productId, request.totalQuantity(), actor.id());
    return inventoryMapper.toResponse(inventory);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void reserve(List<StockLine> lines) {
    try {
      apply(lines, Inventory::reserve);
    } catch (RuntimeException ex) {
      meterRegistry.counter(RESERVATION_FAILURES).increment();
      throw ex;
    }
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void commit(List<StockLine> lines) {
    apply(lines, Inventory::commit);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void release(List<StockLine> lines) {
    apply(lines, Inventory::release);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void restock(List<StockLine> lines) {
    apply(lines, Inventory::restock);
  }

  /**
   * Locks the rows of all lines and applies a stock movement to each.
   *
   * @param lines products and quantities
   * @param movement the movement
   */
  private void apply(List<StockLine> lines, BiConsumer<Inventory, Integer> movement) {
    Map<Long, Integer> quantities =
        lines.stream()
            .collect(Collectors.toMap(StockLine::productId, StockLine::quantity, Integer::sum));
    Map<Long, Inventory> rows = lock(quantities.keySet().stream().toList());
    quantities.forEach((productId, quantity) -> movement.accept(rows.get(productId), quantity));
  }

  /**
   * Locks inventory rows and fails if any product has none.
   *
   * @param productIds product ids
   * @return locked rows by product id
   */
  private Map<Long, Inventory> lock(List<Long> productIds) {
    Map<Long, Inventory> rows =
        inventoryRepository.lockByProductIds(productIds).stream()
            .collect(Collectors.toMap(i -> i.getProduct().getId(), Function.identity()));
    for (Long productId : productIds) {
      if (!rows.containsKey(productId)) {
        throw new ResourceNotFoundException("No inventory for product " + productId);
      }
    }
    return rows;
  }

  /**
   * Loads the inventory of a product or fails with 404.
   *
   * @param productId product id
   * @return the inventory
   */
  private Inventory load(Long productId) {
    return inventoryRepository
        .findByProductId(productId)
        .orElseThrow(() -> new ResourceNotFoundException("No inventory for product " + productId));
  }
}
