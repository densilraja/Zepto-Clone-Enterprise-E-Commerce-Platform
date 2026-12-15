package com.zepto.inventory.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.zepto.category.entity.Category;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.InsufficientStockException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.web.PageResponse;
import com.zepto.inventory.dto.InventoryResponse;
import com.zepto.inventory.dto.InventoryUpdateRequest;
import com.zepto.inventory.dto.StockLine;
import com.zepto.inventory.entity.Inventory;
import com.zepto.inventory.entity.InventoryStatus;
import com.zepto.inventory.mapper.InventoryMapper;
import com.zepto.inventory.repository.InventoryRepository;
import com.zepto.product.entity.Product;
import com.zepto.product.service.ProductService;
import com.zepto.security.AuthenticatedUser;
import com.zepto.support.Entities;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.vendor.entity.BusinessType;
import com.zepto.vendor.entity.Vendor;
import com.zepto.vendor.service.VendorService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/** Unit tests for {@link InventoryServiceImpl}. */
@ExtendWith(MockitoExtension.class)
class InventoryServiceImplTest {

  private static final AuthenticatedUser ADMIN =
      new AuthenticatedUser(1L, "admin@zepto.com", UserRole.ADMIN);
  private static final AuthenticatedUser VENDOR_USER =
      new AuthenticatedUser(2L, "vendor@zepto.com", UserRole.VENDOR);

  @Mock private InventoryRepository inventoryRepository;
  @Mock private ProductService productService;
  @Mock private VendorService vendorService;
  @Mock private InventoryMapper inventoryMapper;

  private SimpleMeterRegistry meterRegistry;
  private InventoryServiceImpl service;

  @BeforeEach
  void setUp() {
    meterRegistry = new SimpleMeterRegistry();
    service =
        new InventoryServiceImpl(
            inventoryRepository, productService, vendorService, inventoryMapper, meterRegistry);
  }

  @Test
  @DisplayName("list as admin queries all vendors with null vendorId")
  void list_asAdmin_passesNullVendorId() {
    Pageable pageable = PageRequest.of(0, 10);
    Inventory inventory = inventory(10L, "Milk", 5, 10);
    InventoryResponse mapped = response(inventory);
    when(inventoryRepository.search(null, InventoryStatus.LOW_STOCK, pageable))
        .thenReturn(new PageImpl<>(List.of(inventory), pageable, 1));
    when(inventoryMapper.toResponse(inventory)).thenReturn(mapped);

    PageResponse<InventoryResponse> page = service.list(ADMIN, InventoryStatus.LOW_STOCK, pageable);

    assertThat(page.content()).containsExactly(mapped);
    assertThat(page.totalElements()).isEqualTo(1);
    verifyNoInteractions(vendorService);
  }

  @Test
  @DisplayName("list as vendor scopes query to the active vendor id")
  void list_asVendor_scopesToActiveVendor() {
    Pageable pageable = PageRequest.of(0, 10);
    Vendor vendor = activeVendor(42L);
    Inventory inventory = inventory(10L, "Milk", 25, 10);
    InventoryResponse mapped = response(inventory);
    when(vendorService.requireActiveVendor(VENDOR_USER.id())).thenReturn(vendor);
    when(inventoryRepository.search(42L, null, pageable))
        .thenReturn(new PageImpl<>(List.of(inventory), pageable, 1));
    when(inventoryMapper.toResponse(inventory)).thenReturn(mapped);

    PageResponse<InventoryResponse> page = service.list(VENDOR_USER, null, pageable);

    assertThat(page.content()).containsExactly(mapped);
    verify(inventoryRepository).search(42L, null, pageable);
  }

  @Test
  @DisplayName("get checks product manageability and returns mapped inventory")
  void get_existingInventory_returnsMappedResponse() {
    Inventory inventory = inventory(10L, "Bread", 20, 5);
    InventoryResponse mapped = response(inventory);
    when(inventoryRepository.findByProductId(10L)).thenReturn(Optional.of(inventory));
    when(inventoryMapper.toResponse(inventory)).thenReturn(mapped);

    InventoryResponse result = service.get(ADMIN, 10L);

    assertThat(result).isEqualTo(mapped);
    verify(productService).requireManageable(ADMIN, 10L);
  }

  @Test
  @DisplayName("get throws ResourceNotFoundException when product has no inventory row")
  void get_missingInventory_throwsResourceNotFound() {
    when(inventoryRepository.findByProductId(99L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.get(ADMIN, 99L))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessageContaining("99");
    verify(productService).requireManageable(ADMIN, 99L);
  }

  @Test
  @DisplayName("update locks row, trims warehouse, updates stock, and returns response")
  void update_validRequest_updatesStockAndTrimsWarehouse() {
    Inventory inventory = inventory(10L, "Eggs", 10, 5);
    InventoryResponse mapped = response(inventory);
    InventoryUpdateRequest request = new InventoryUpdateRequest(50, 8, "  BLR-02  ");
    when(inventoryRepository.lockByProductIds(List.of(10L))).thenReturn(List.of(inventory));
    when(inventoryMapper.toResponse(inventory)).thenReturn(mapped);

    InventoryResponse result = service.update(ADMIN, 10L, request);

    assertThat(result).isEqualTo(mapped);
    assertThat(inventory.getTotalQuantity()).isEqualTo(50);
    assertThat(inventory.getLowStockThreshold()).isEqualTo(8);
    assertThat(inventory.getWarehouse()).isEqualTo("BLR-02");
    assertThat(inventory.getStatus()).isEqualTo(InventoryStatus.IN_STOCK);
    verify(productService).requireManageable(ADMIN, 10L);
  }

  @Test
  @DisplayName("update rejects total quantity below currently reserved stock")
  void update_totalBelowReserved_throwsBusinessException() {
    Inventory inventory = inventory(10L, "Eggs", 20, 5);
    inventory.reserve(10);
    InventoryUpdateRequest request = new InventoryUpdateRequest(5, 5, "BLR-01");
    when(inventoryRepository.lockByProductIds(List.of(10L))).thenReturn(List.of(inventory));

    assertThatThrownBy(() -> service.update(ADMIN, 10L, request))
        .isInstanceOf(BusinessException.class)
        .extracting(ex -> ((BusinessException) ex).getErrorCode())
        .isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION);
  }

  @Test
  @DisplayName("update throws ResourceNotFoundException when locked row is missing")
  void update_missingInventoryRow_throwsResourceNotFound() {
    InventoryUpdateRequest request = new InventoryUpdateRequest(50, 5, "BLR-01");
    when(inventoryRepository.lockByProductIds(List.of(10L))).thenReturn(List.of());

    assertThatThrownBy(() -> service.update(ADMIN, 10L, request))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  @DisplayName("reserve merges duplicate product lines and holds requested stock")
  void reserve_sufficientStock_mergesDuplicateLinesAndReserves() {
    Inventory inventory = inventory(10L, "Milk", 20, 5);
    when(inventoryRepository.lockByProductIds(List.of(10L))).thenReturn(List.of(inventory));

    service.reserve(List.of(new StockLine(10L, 3), new StockLine(10L, 2)));

    assertThat(inventory.getReservedQuantity()).isEqualTo(5);
    assertThat(inventory.getAvailableQuantity()).isEqualTo(15);
    assertThat(meterRegistry.find(InventoryServiceImpl.RESERVATION_FAILURES).counter()).isNull();
  }

  @Test
  @DisplayName("reserve throws InsufficientStockException and increments failure metric")
  void reserve_insufficientStock_incrementsFailureCounterAndThrows() {
    Inventory inventory = inventory(10L, "Milk", 3, 5);
    when(inventoryRepository.lockByProductIds(List.of(10L))).thenReturn(List.of(inventory));

    assertThatThrownBy(() -> service.reserve(List.of(new StockLine(10L, 5))))
        .isInstanceOf(InsufficientStockException.class)
        .hasMessageContaining("Milk");
    assertThat(meterRegistry.counter(InventoryServiceImpl.RESERVATION_FAILURES).count())
        .isEqualTo(1.0);
  }

  @Test
  @DisplayName("reserve increments failure metric when a product has no inventory row")
  void reserve_missingInventory_incrementsFailureCounterAndThrows() {
    when(inventoryRepository.lockByProductIds(List.of(10L))).thenReturn(List.of());

    assertThatThrownBy(() -> service.reserve(List.of(new StockLine(10L, 2))))
        .isInstanceOf(ResourceNotFoundException.class);
    assertThat(meterRegistry.counter(InventoryServiceImpl.RESERVATION_FAILURES).count())
        .isEqualTo(1.0);
  }

  @Test
  @DisplayName("commit deducts both total and reserved quantities")
  void commit_reservedStock_reducesTotalAndReserved() {
    Inventory inventory = inventory(10L, "Milk", 20, 5);
    inventory.reserve(6);
    when(inventoryRepository.lockByProductIds(List.of(10L))).thenReturn(List.of(inventory));

    service.commit(List.of(new StockLine(10L, 6)));

    assertThat(inventory.getTotalQuantity()).isEqualTo(14);
    assertThat(inventory.getReservedQuantity()).isEqualTo(0);
    assertThat(inventory.getAvailableQuantity()).isEqualTo(14);
  }

  @Test
  @DisplayName("commit rejects committing more units than are reserved")
  void commit_exceedsReserved_throwsBusinessException() {
    Inventory inventory = inventory(10L, "Milk", 20, 5);
    inventory.reserve(2);
    when(inventoryRepository.lockByProductIds(List.of(10L))).thenReturn(List.of(inventory));

    assertThatThrownBy(() -> service.commit(List.of(new StockLine(10L, 5))))
        .isInstanceOf(BusinessException.class)
        .extracting(ex -> ((BusinessException) ex).getErrorCode())
        .isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION);
  }

  @Test
  @DisplayName("release returns reserved units to available stock without changing total")
  void release_reservedStock_reducesReservedOnly() {
    Inventory inventory = inventory(10L, "Milk", 20, 5);
    inventory.reserve(5);
    when(inventoryRepository.lockByProductIds(List.of(10L))).thenReturn(List.of(inventory));

    service.release(List.of(new StockLine(10L, 5)));

    assertThat(inventory.getTotalQuantity()).isEqualTo(20);
    assertThat(inventory.getReservedQuantity()).isEqualTo(0);
    assertThat(inventory.getAvailableQuantity()).isEqualTo(20);
  }

  @Test
  @DisplayName("restock adds returned units back to total physical stock")
  void restock_validQuantity_increasesTotal() {
    Inventory inventory = inventory(10L, "Milk", 10, 5);
    when(inventoryRepository.lockByProductIds(List.of(10L))).thenReturn(List.of(inventory));

    service.restock(List.of(new StockLine(10L, 4)));

    assertThat(inventory.getTotalQuantity()).isEqualTo(14);
    assertThat(inventory.getAvailableQuantity()).isEqualTo(14);
  }

  private static Inventory inventory(Long productId, String name, int total, int threshold) {
    Category category =
        Entities.withId(
            Category.builder().name("Dairy").imageUrl("https://cdn.zepto.com/dairy.png").build(),
            1L);
    Product product =
        Entities.withId(
            Product.builder()
                .name(name)
                .price(new BigDecimal("60.00"))
                .unit("1 L")
                .category(category)
                .build(),
            productId);
    return Entities.withId(new Inventory(product, total, threshold, "BLR-01"), productId + 100);
  }

  private static InventoryResponse response(Inventory inventory) {
    return new InventoryResponse(
        inventory.getId(),
        inventory.getProduct().getId(),
        inventory.getProduct().getName(),
        inventory.getTotalQuantity(),
        inventory.getReservedQuantity(),
        inventory.getAvailableQuantity(),
        inventory.getLowStockThreshold(),
        inventory.getWarehouse(),
        inventory.getStatus(),
        Instant.EPOCH);
  }

  private static Vendor activeVendor(Long vendorId) {
    User owner =
        Entities.withId(
            User.builder()
                .firstName("Raj")
                .lastName("Store")
                .email("vendor@zepto.com")
                .passwordHash("hash")
                .phone("9876543210")
                .role(UserRole.VENDOR)
                .build(),
            VENDOR_USER.id());
    return Entities.withId(
        Vendor.builder()
            .shopName("Fresh Mart")
            .gstNumber("29ABCDE1234F1Z5")
            .businessType(BusinessType.GROCERY)
            .user(owner)
            .build(),
        vendorId);
  }
}
