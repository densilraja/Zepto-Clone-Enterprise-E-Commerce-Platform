package com.zepto.product.service.impl;

import com.zepto.category.entity.Category;
import com.zepto.category.service.CategoryService;
import com.zepto.common.cache.CacheNames;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.ResourceAlreadyExistsException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.web.PageResponse;
import com.zepto.inventory.entity.Inventory;
import com.zepto.inventory.repository.InventoryRepository;
import com.zepto.product.dto.ProductRequest;
import com.zepto.product.dto.ProductResponse;
import com.zepto.product.dto.ProductSearchCriteria;
import com.zepto.product.entity.Product;
import com.zepto.product.mapper.ProductMapper;
import com.zepto.product.repository.ProductRepository;
import com.zepto.product.repository.ProductSpecifications;
import com.zepto.product.service.ProductService;
import com.zepto.security.AuthenticatedUser;
import com.zepto.vendor.entity.Vendor;
import com.zepto.vendor.service.VendorService;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Default {@link ProductService}. */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

  /** Default warehouse assigned to the inventory record of a new product. */
  static final String DEFAULT_WAREHOUSE = "MAIN";

  private final ProductRepository productRepository;
  private final InventoryRepository inventoryRepository;
  private final CategoryService categoryService;
  private final VendorService vendorService;
  private final ProductMapper productMapper;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PageResponse<ProductResponse> search(ProductSearchCriteria criteria, Pageable pageable) {
    return toPage(
        productRepository.findAll(ProductSpecifications.matching(criteria, true), pageable));
  }

  /** {@inheritDoc} */
  @Override
  @Cacheable(value = CacheNames.PRODUCT_BY_ID, key = "#productId")
  @Transactional(readOnly = true)
  public ProductResponse getVisible(Long productId) {
    Product product = load(productId);
    if (!product.isPurchasable()) {
      throw ResourceNotFoundException.of("Product", productId);
    }
    return toResponse(product);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PageResponse<ProductResponse> searchManaged(
      AuthenticatedUser actor, ProductSearchCriteria criteria, Pageable pageable) {
    ProductSearchCriteria scoped =
        actor.isAdmin()
            ? criteria
            : criteria.forVendor(vendorService.requireActiveVendor(actor.id()).getId());
    return toPage(
        productRepository.findAll(ProductSpecifications.matching(scoped, false), pageable));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public ProductResponse getManaged(AuthenticatedUser actor, Long productId) {
    return toResponse(requireManageable(actor, productId));
  }

  /** {@inheritDoc} */
  @Override
  @CacheEvict(value = CacheNames.PRODUCT_BY_ID, allEntries = true)
  @Transactional
  public ProductResponse create(AuthenticatedUser actor, ProductRequest request) {
    Vendor vendor = actor.isAdmin() ? null : vendorService.requireActiveVendor(actor.id());
    Long vendorId = vendor == null ? null : vendor.getId();
    String name = request.name().trim();
    if (productRepository.existsActiveName(name, vendorId)) {
      throw new ResourceAlreadyExistsException("A product named '" + name + "' already exists");
    }
    Category category = categoryService.require(request.categoryId());
    Product product =
        Product.builder()
            .name(name)
            .description(request.description())
            .price(request.price())
            .discountPrice(request.discountPrice())
            .brand(request.brand())
            .unit(request.unit())
            .category(category)
            .vendor(vendor)
            .build();
    product.setActive(request.active() == null || request.active());
    productRepository.save(product);
    inventoryRepository.save(
        new Inventory(product, 0, Inventory.DEFAULT_LOW_STOCK_THRESHOLD, DEFAULT_WAREHOUSE));
    log.info("Product {} created by user {}", product.getId(), actor.id());
    return productMapper.toResponse(product, 0);
  }

  /** {@inheritDoc} */
  @Override
  @CacheEvict(value = CacheNames.PRODUCT_BY_ID, allEntries = true)
  @Transactional
  public ProductResponse update(AuthenticatedUser actor, Long productId, ProductRequest request) {
    Product product = requireManageable(actor, productId);
    String name = request.name().trim();
    Long vendorId = product.getVendor() == null ? null : product.getVendor().getId();
    if (!product.getName().equalsIgnoreCase(name)
        && productRepository.existsActiveName(name, vendorId)) {
      throw new ResourceAlreadyExistsException("A product named '" + name + "' already exists");
    }
    if (!Objects.equals(product.getCategory().getId(), request.categoryId())) {
      product.setCategory(categoryService.require(request.categoryId()));
    }
    product.setName(name);
    product.setDescription(request.description());
    product.setPrice(request.price());
    product.setDiscountPrice(request.discountPrice());
    product.setBrand(request.brand());
    product.setUnit(request.unit());
    if (request.active() != null) {
      product.setActive(request.active());
    }
    log.info("Product {} updated by user {}", productId, actor.id());
    return toResponse(product);
  }

  /** {@inheritDoc} */
  @Override
  @CacheEvict(value = CacheNames.PRODUCT_BY_ID, allEntries = true)
  @Transactional
  public void delete(AuthenticatedUser actor, Long productId) {
    Product product = requireManageable(actor, productId);
    product.setDeletedAt(clock.instant());
    product.setActive(false);
    log.info("Product {} soft-deleted by user {}", productId, actor.id());
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public Product requireManageable(AuthenticatedUser actor, Long productId) {
    Product product = load(productId);
    if (actor.isAdmin()) {
      return product;
    }
    Vendor vendor = vendorService.requireActiveVendor(actor.id());
    if (product.getVendor() == null || !product.getVendor().getId().equals(vendor.getId())) {
      throw ResourceNotFoundException.of("Product", productId);
    }
    return product;
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public Product requirePurchasable(Long productId) {
    Product product = load(productId);
    if (!product.isPurchasable()) {
      throw new BusinessException(
          ErrorCode.PRODUCT_UNAVAILABLE, product.getName() + " is not available right now");
    }
    return product;
  }

  /**
   * Loads a non-deleted product or fails with 404.
   *
   * @param productId product id
   * @return the product
   */
  private Product load(Long productId) {
    return productRepository
        .findByIdAndDeletedAtIsNull(productId)
        .orElseThrow(() -> ResourceNotFoundException.of("Product", productId));
  }

  /**
   * Maps a page of products, looking up availability for the whole page in one query.
   *
   * @param page page of products
   * @return the page response
   */
  private PageResponse<ProductResponse> toPage(Page<Product> page) {
    List<Long> ids = page.getContent().stream().map(Product::getId).toList();
    Map<Long, Integer> available = availability(ids);
    return PageResponse.from(
        page, p -> productMapper.toResponse(p, available.getOrDefault(p.getId(), 0)));
  }

  /**
   * Maps one product with its availability.
   *
   * @param product the product
   * @return the response
   */
  private ProductResponse toResponse(Product product) {
    return productMapper.toResponse(
        product, availability(List.of(product.getId())).getOrDefault(product.getId(), 0));
  }

  /**
   * Returns available stock per product id.
   *
   * @param productIds product ids
   * @return map of product id to available units; missing ids have none
   */
  private Map<Long, Integer> availability(List<Long> productIds) {
    if (productIds.isEmpty()) {
      return Map.of();
    }
    return inventoryRepository.findAvailability(productIds).stream()
        .collect(
            java.util.stream.Collectors.toMap(
                InventoryRepository.Availability::productId,
                InventoryRepository.Availability::available));
  }
}
