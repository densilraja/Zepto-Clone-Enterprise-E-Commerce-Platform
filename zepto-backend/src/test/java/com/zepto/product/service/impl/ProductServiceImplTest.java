package com.zepto.product.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.zepto.category.entity.Category;
import com.zepto.category.service.CategoryService;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.ResourceAlreadyExistsException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.web.PageResponse;
import com.zepto.inventory.entity.Inventory;
import com.zepto.inventory.repository.InventoryRepository;
import com.zepto.inventory.repository.InventoryRepository.Availability;
import com.zepto.product.dto.ProductRequest;
import com.zepto.product.dto.ProductResponse;
import com.zepto.product.dto.ProductSearchCriteria;
import com.zepto.product.entity.Product;
import com.zepto.product.mapper.ProductMapperImpl;
import com.zepto.product.repository.ProductRepository;
import com.zepto.security.AuthenticatedUser;
import com.zepto.support.Entities;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.vendor.entity.BusinessType;
import com.zepto.vendor.entity.Vendor;
import com.zepto.vendor.entity.VendorStatus;
import com.zepto.vendor.service.VendorService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

/** Unit tests for {@link ProductServiceImpl} catalogue, ownership and availability rules. */
@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

  private static final Instant NOW = Instant.parse("2026-06-01T10:00:00Z");

  @Mock private ProductRepository productRepository;
  @Mock private InventoryRepository inventoryRepository;
  @Mock private CategoryService categoryService;
  @Mock private VendorService vendorService;

  private ProductServiceImpl service;
  private AuthenticatedUser admin;
  private AuthenticatedUser vendorActor;
  private Category fruits;
  private Vendor vendor;

  @BeforeEach
  void setUp() {
    service =
        new ProductServiceImpl(
            productRepository,
            inventoryRepository,
            categoryService,
            vendorService,
            new ProductMapperImpl(),
            Clock.fixed(NOW, ZoneOffset.UTC));
    admin = new AuthenticatedUser(1L, "admin@example.com", UserRole.ADMIN);
    vendorActor = new AuthenticatedUser(2L, "vendor@example.com", UserRole.VENDOR);
    fruits = category(10L, "Fruits", true);
    vendor = vendor(100L, 2L, "Fresh Mart");
  }

  @Test
  @SuppressWarnings("unchecked")
  void searchReturnsPagedProductsWithBatchAvailability() {
    Pageable pageable = PageRequest.of(0, 10);
    Product mango = product(1L, "Mango", fruits, vendor, true);
    Product apple = product(2L, "Apple", fruits, null, true);
    given(productRepository.findAll(any(Specification.class), eq(pageable)))
        .willReturn(new PageImpl<>(List.of(mango, apple)));
    given(inventoryRepository.findAvailability(List.of(1L, 2L)))
        .willReturn(List.of(new Availability(1L, 12)));

    PageResponse<ProductResponse> page =
        service.search(new ProductSearchCriteria(null, null, null, null, null, null), pageable);

    assertThat(page.content()).hasSize(2);
    assertThat(page.content().get(0).availableQuantity()).isEqualTo(12);
    assertThat(page.content().get(0).inStock()).isTrue();
    assertThat(page.content().get(1).availableQuantity()).isZero();
    assertThat(page.content().get(1).inStock()).isFalse();
  }

  @Test
  @SuppressWarnings("unchecked")
  void searchSkipsAvailabilityQueryWhenPageIsEmpty() {
    Pageable pageable = PageRequest.of(0, 10);
    given(productRepository.findAll(any(Specification.class), eq(pageable)))
        .willReturn(new PageImpl<>(List.of()));

    PageResponse<ProductResponse> page =
        service.search(new ProductSearchCriteria("none", null, null, null, null, null), pageable);

    assertThat(page.content()).isEmpty();
    verifyNoInteractions(inventoryRepository);
  }

  @Test
  void getVisibleReturnsPurchasableProductWithAvailability() {
    Product mango = product(1L, "Mango", fruits, vendor, true);
    given(productRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(mango));
    given(inventoryRepository.findAvailability(List.of(1L)))
        .willReturn(List.of(new Availability(1L, 7)));

    ProductResponse response = service.getVisible(1L);

    assertThat(response.id()).isEqualTo(1L);
    assertThat(response.availableQuantity()).isEqualTo(7);
    assertThat(response.inStock()).isTrue();
    assertThat(response.vendorName()).isEqualTo("Fresh Mart");
  }

  @Test
  void getVisibleThrowsWhenProductMissingOrNotPurchasable() {
    given(productRepository.findByIdAndDeletedAtIsNull(99L)).willReturn(Optional.empty());
    assertThatThrownBy(() -> service.getVisible(99L)).isInstanceOf(ResourceNotFoundException.class);

    Product inactive = product(2L, "Inactive", fruits, vendor, false);
    given(productRepository.findByIdAndDeletedAtIsNull(2L)).willReturn(Optional.of(inactive));
    assertThatThrownBy(() -> service.getVisible(2L)).isInstanceOf(ResourceNotFoundException.class);

    Category hiddenCategory = category(11L, "Hidden", false);
    Product hidden = product(3L, "Hidden", hiddenCategory, vendor, true);
    given(productRepository.findByIdAndDeletedAtIsNull(3L)).willReturn(Optional.of(hidden));
    assertThatThrownBy(() -> service.getVisible(3L)).isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  @SuppressWarnings("unchecked")
  void searchManagedAsAdminDoesNotResolveVendor() {
    Pageable pageable = PageRequest.of(0, 10);
    Product mango = product(1L, "Mango", fruits, vendor, true);
    given(productRepository.findAll(any(Specification.class), eq(pageable)))
        .willReturn(new PageImpl<>(List.of(mango)));
    given(inventoryRepository.findAvailability(List.of(1L))).willReturn(List.of());

    PageResponse<ProductResponse> page =
        service.searchManaged(
            admin, new ProductSearchCriteria(null, null, null, null, null, null), pageable);

    assertThat(page.content()).hasSize(1);
    verifyNoInteractions(vendorService);
  }

  @Test
  @SuppressWarnings("unchecked")
  void searchManagedAsVendorScopesToActiveVendor() {
    Pageable pageable = PageRequest.of(0, 10);
    given(vendorService.requireActiveVendor(2L)).willReturn(vendor);
    given(productRepository.findAll(any(Specification.class), eq(pageable)))
        .willReturn(new PageImpl<>(List.of()));

    PageResponse<ProductResponse> page =
        service.searchManaged(
            vendorActor, new ProductSearchCriteria(null, null, null, null, null, null), pageable);

    assertThat(page.content()).isEmpty();
    verify(vendorService).requireActiveVendor(2L);
  }

  @Test
  void getManagedAllowsAdminAndOwningVendor() {
    Product mango = product(1L, "Mango", fruits, vendor, true);
    given(productRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(mango));
    given(inventoryRepository.findAvailability(List.of(1L)))
        .willReturn(List.of(new Availability(1L, 5)));
    given(vendorService.requireActiveVendor(2L)).willReturn(vendor);

    assertThat(service.getManaged(admin, 1L).id()).isEqualTo(1L);
    assertThat(service.getManaged(vendorActor, 1L).id()).isEqualTo(1L);
  }

  @Test
  void getManagedRejectsVendorAccessingOtherVendorsOrPlatformProduct() {
    Vendor otherVendor = vendor(200L, 3L, "Other Shop");
    Product otherProduct = product(5L, "Other", fruits, otherVendor, true);
    Product platformProduct = product(6L, "Platform", fruits, null, true);
    given(vendorService.requireActiveVendor(2L)).willReturn(vendor);
    given(productRepository.findByIdAndDeletedAtIsNull(5L)).willReturn(Optional.of(otherProduct));
    given(productRepository.findByIdAndDeletedAtIsNull(6L))
        .willReturn(Optional.of(platformProduct));

    assertThatThrownBy(() -> service.getManaged(vendorActor, 5L))
        .isInstanceOf(ResourceNotFoundException.class);
    assertThatThrownBy(() -> service.getManaged(vendorActor, 6L))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  void createAsAdminSavesPlatformProductAndInitialInventory() {
    given(productRepository.existsActiveName("Alphonso Mango", null)).willReturn(false);
    given(categoryService.require(10L)).willReturn(fruits);

    ProductResponse response = service.create(admin, request("  Alphonso Mango ", 10L, null));

    ArgumentCaptor<Product> productCaptor = ArgumentCaptor.forClass(Product.class);
    ArgumentCaptor<Inventory> inventoryCaptor = ArgumentCaptor.forClass(Inventory.class);
    verify(productRepository).save(productCaptor.capture());
    verify(inventoryRepository).save(inventoryCaptor.capture());

    Product saved = productCaptor.getValue();
    assertThat(saved.getName()).isEqualTo("Alphonso Mango");
    assertThat(saved.getVendor()).isNull();
    assertThat(saved.isActive()).isTrue();

    Inventory inventory = inventoryCaptor.getValue();
    assertThat(inventory.getProduct()).isSameAs(saved);
    assertThat(inventory.getTotalQuantity()).isZero();
    assertThat(inventory.getLowStockThreshold()).isEqualTo(Inventory.DEFAULT_LOW_STOCK_THRESHOLD);
    assertThat(inventory.getWarehouse()).isEqualTo(ProductServiceImpl.DEFAULT_WAREHOUSE);

    assertThat(response.availableQuantity()).isZero();
    assertThat(response.inStock()).isFalse();
    verifyNoInteractions(vendorService);
  }

  @Test
  void createAsVendorAttachesVendorAndRespectsExplicitInactiveFlag() {
    given(vendorService.requireActiveVendor(2L)).willReturn(vendor);
    given(productRepository.existsActiveName("Organic Milk", 100L)).willReturn(false);
    given(categoryService.require(10L)).willReturn(fruits);

    ProductResponse response = service.create(vendorActor, request("Organic Milk", 10L, false));

    assertThat(response.active()).isFalse();
    assertThat(response.vendorId()).isEqualTo(100L);
    verify(productRepository).save(any(Product.class));
    verify(inventoryRepository).save(any(Inventory.class));
  }

  @Test
  void createRejectsDuplicateProductName() {
    given(vendorService.requireActiveVendor(2L)).willReturn(vendor);
    given(productRepository.existsActiveName("Mango", 100L)).willReturn(true);

    assertThatThrownBy(() -> service.create(vendorActor, request("  Mango ", 10L, true)))
        .isInstanceOf(ResourceAlreadyExistsException.class)
        .hasMessageContaining("Mango");

    verify(productRepository, never()).save(any());
    verifyNoInteractions(inventoryRepository);
  }

  @Test
  void updateChangesFieldsAndCategoryWhenModified() {
    Category dairy = category(20L, "Dairy", true);
    Product existing = product(1L, "Mango", fruits, vendor, true);
    given(productRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(existing));
    given(vendorService.requireActiveVendor(2L)).willReturn(vendor);
    given(productRepository.existsActiveName("Mango Lassi", 100L)).willReturn(false);
    given(categoryService.require(20L)).willReturn(dairy);
    given(inventoryRepository.findAvailability(List.of(1L)))
        .willReturn(List.of(new Availability(1L, 9)));

    ProductResponse response =
        service.update(vendorActor, 1L, request(" Mango Lassi ", 20L, false));

    assertThat(response.name()).isEqualTo("Mango Lassi");
    assertThat(response.categoryId()).isEqualTo(20L);
    assertThat(response.active()).isFalse();
    assertThat(response.availableQuantity()).isEqualTo(9);
  }

  @Test
  void updateSkipsRedundantChecksWhenNameAndCategoryAreUnchanged() {
    Product existing = product(1L, "Mango", fruits, vendor, false);
    given(productRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(existing));
    given(inventoryRepository.findAvailability(List.of(1L))).willReturn(List.of());

    ProductResponse response = service.update(admin, 1L, request(" mango ", 10L, null));

    assertThat(response.name()).isEqualTo("mango");
    assertThat(response.active()).isFalse();
    verify(productRepository, never()).existsActiveName(anyString(), any());
    verify(categoryService, never()).require(anyLong());
  }

  @Test
  void updateRejectsDuplicateNewName() {
    Product existing = product(1L, "Mango", fruits, vendor, true);
    given(productRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(existing));
    given(productRepository.existsActiveName("Apple", 100L)).willReturn(true);

    assertThatThrownBy(() -> service.update(admin, 1L, request("Apple", 10L, true)))
        .isInstanceOf(ResourceAlreadyExistsException.class)
        .hasMessageContaining("Apple");
  }

  @Test
  void updateRejectsUnauthorizedVendor() {
    Vendor other = vendor(200L, 3L, "Other");
    Product existing = product(1L, "Mango", fruits, other, true);
    given(productRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(existing));
    given(vendorService.requireActiveVendor(2L)).willReturn(vendor);

    assertThatThrownBy(() -> service.update(vendorActor, 1L, request("Mango", 10L, true)))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  void deleteSoftDeletesProductAndMarksInactive() {
    Product existing = product(1L, "Mango", fruits, vendor, true);
    given(productRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(existing));
    given(vendorService.requireActiveVendor(2L)).willReturn(vendor);

    service.delete(vendorActor, 1L);

    assertThat(existing.getDeletedAt()).isEqualTo(NOW);
    assertThat(existing.isActive()).isFalse();
  }

  @Test
  void deleteRejectsUnauthorizedVendor() {
    Product platformProduct = product(1L, "Mango", fruits, null, true);
    given(productRepository.findByIdAndDeletedAtIsNull(1L))
        .willReturn(Optional.of(platformProduct));
    given(vendorService.requireActiveVendor(2L)).willReturn(vendor);

    assertThatThrownBy(() -> service.delete(vendorActor, 1L))
        .isInstanceOf(ResourceNotFoundException.class);

    assertThat(platformProduct.getDeletedAt()).isNull();
  }

  @Test
  void requirePurchasableReturnsActiveProductAndRejectsUnavailableOrMissing() {
    Product purchasable = product(1L, "Mango", fruits, vendor, true);
    Product inactive = product(2L, "Inactive Mango", fruits, vendor, false);
    given(productRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(purchasable));
    given(productRepository.findByIdAndDeletedAtIsNull(2L)).willReturn(Optional.of(inactive));
    given(productRepository.findByIdAndDeletedAtIsNull(3L)).willReturn(Optional.empty());

    assertThat(service.requirePurchasable(1L)).isSameAs(purchasable);

    assertThatThrownBy(() -> service.requirePurchasable(2L))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("Inactive Mango")
        .extracting("errorCode")
        .isEqualTo(ErrorCode.PRODUCT_UNAVAILABLE);

    assertThatThrownBy(() -> service.requirePurchasable(3L))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  private static Category category(long id, String name, boolean active) {
    Category category =
        Entities.withId(
            Category.builder().name(name).description("Desc").imageUrl("/img/c.png").build(), id);
    category.setActive(active);
    return category;
  }

  private static Vendor vendor(long id, long userId, String shopName) {
    User owner =
        Entities.withId(
            User.builder()
                .firstName("V")
                .lastName("Owner")
                .email("v" + userId + "@example.com")
                .phone("987654321" + userId)
                .passwordHash("hash")
                .role(UserRole.VENDOR)
                .build(),
            userId);
    Vendor v =
        Entities.withId(
            Vendor.builder()
                .shopName(shopName)
                .gstNumber("29ABCDE1234F1Z" + (id % 10))
                .businessType(BusinessType.GROCERY)
                .user(owner)
                .build(),
            id);
    v.setStatus(VendorStatus.APPROVED);
    return v;
  }

  private static Product product(
      long id, String name, Category category, Vendor vendor, boolean active) {
    Product product =
        Entities.withId(
            Product.builder()
                .name(name)
                .description("Fresh")
                .price(new BigDecimal("199.00"))
                .discountPrice(new BigDecimal("149.00"))
                .brand("Farm")
                .unit("1 kg")
                .category(category)
                .vendor(vendor)
                .build(),
            id);
    product.setActive(active);
    return product;
  }

  private static ProductRequest request(String name, Long categoryId, Boolean active) {
    return new ProductRequest(
        name,
        "Fresh",
        new BigDecimal("199.00"),
        new BigDecimal("149.00"),
        "Farm",
        "1 kg",
        categoryId,
        active);
  }
}
