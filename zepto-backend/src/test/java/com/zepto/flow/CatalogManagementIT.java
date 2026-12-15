package com.zepto.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.category.dto.CategoryRequest;
import com.zepto.category.entity.Category;
import com.zepto.coupon.dto.CouponRequest;
import com.zepto.coupon.entity.DiscountType;
import com.zepto.inventory.dto.InventoryUpdateRequest;
import com.zepto.product.dto.ProductRequest;
import com.zepto.product.entity.Product;
import com.zepto.support.IntegrationTest;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.vendor.dto.VendorDecisionRequest;
import com.zepto.vendor.entity.Vendor;
import com.zepto.vendor.entity.VendorStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

/** Admin and vendor management of categories, products, images, stock, coupons and vendors. */
class CatalogManagementIT extends IntegrationTest {

  private static final byte[] PNG = {
    (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'
  };

  private User admin;
  private Vendor vendor;
  private Category category;

  @BeforeEach
  void setUp() {
    admin = data.user(UserRole.ADMIN);
    vendor = data.vendor(VendorStatus.APPROVED);
    category = data.category();
  }

  @Test
  void adminManagesCategories() throws Exception {
    long id =
        idFrom(
            call(
                    post("/api/v1/admin/categories"),
                    admin,
                    new CategoryRequest(
                        "Bakery", "Fresh bread", "https://img.example.com/b.jpg", true))
                .andExpect(status().isCreated()),
            "/id");
    call(
            post("/api/v1/admin/categories"),
            admin,
            new CategoryRequest("Bakery", null, "https://img.example.com/b.jpg", true))
        .andExpect(status().isConflict());
    call(
            put("/api/v1/admin/categories/" + id),
            admin,
            new CategoryRequest("Bakery & Cakes", null, "/img/b.jpg", false))
        .andExpect(jsonPath("$.data.name").value("Bakery & Cakes"))
        .andExpect(jsonPath("$.data.active").value(false));
    call(get("/api/v1/categories/" + id), null, null).andExpect(status().isNotFound());
    call(get("/api/v1/categories"), null, null).andExpect(jsonPath("$.data.length()").value(1));
    call(get("/api/v1/admin/categories"), admin, null)
        .andExpect(jsonPath("$.data.totalElements").value(2));

    data.product(category, null, "10.00", 1);
    call(delete("/api/v1/admin/categories/" + category.getId()), admin, null)
        .andExpect(status().isUnprocessableEntity());
    call(delete("/api/v1/admin/categories/" + id), admin, null).andExpect(status().isOk());
  }

  @Test
  void vendorManagesOwnProductsImagesAndStock() throws Exception {
    User vendorUser = vendor.getUser();
    ProductRequest request =
        new ProductRequest(
            "Basmati Rice",
            "Aged rice",
            new BigDecimal("199.00"),
            new BigDecimal("179.00"),
            "India Gate",
            "1 kg",
            category.getId(),
            true);
    long productId =
        idFrom(
            call(post("/api/v1/manage/products"), vendorUser, request)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.effectivePrice").value(179.00))
                .andExpect(jsonPath("$.data.inStock").value(false)),
            "/id");
    call(post("/api/v1/manage/products"), vendorUser, request).andExpect(status().isConflict());

    ProductRequest badDiscount =
        new ProductRequest(
            "Rice 2",
            null,
            new BigDecimal("10.00"),
            new BigDecimal("12.00"),
            null,
            null,
            category.getId(),
            true);
    call(post("/api/v1/manage/products"), vendorUser, badDiscount)
        .andExpect(status().isBadRequest());

    call(
            put("/api/v1/manage/inventory/products/" + productId),
            vendorUser,
            new InventoryUpdateRequest(25, 5, "BLR-1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("IN_STOCK"))
        .andExpect(jsonPath("$.data.availableQuantity").value(25));
    call(get("/api/v1/manage/inventory?status=IN_STOCK"), vendorUser, null)
        .andExpect(jsonPath("$.data.totalElements").value(1));

    long imageId =
        idFrom(
            mvc.perform(
                    multipart("/api/v1/manage/products/" + productId + "/images")
                        .file(new MockMultipartFile("file", "a.png", "image/png", PNG))
                        .header("Authorization", data.bearer(vendorUser)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.sortOrder").value(0)),
            "/id");
    mvc.perform(
            multipart("/api/v1/manage/products/" + productId + "/images")
                .file(
                    new MockMultipartFile(
                        "file", "a.exe", "image/png", "MZ-not-an-image".getBytes()))
                .header("Authorization", data.bearer(vendorUser)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("INVALID_FILE"));

    call(get("/api/v1/products/" + productId), null, null)
        .andExpect(jsonPath("$.data.images.length()").value(1))
        .andExpect(jsonPath("$.data.availableQuantity").value(25));
    call(get("/api/v1/products?q=basmati&minPrice=100&maxPrice=200&inStock=true"), null, null)
        .andExpect(jsonPath("$.data.totalElements").value(1));
    call(get("/api/v1/products?categoryId=" + category.getId() + "&maxPrice=50"), null, null)
        .andExpect(jsonPath("$.data.totalElements").value(0));

    ProductRequest update =
        new ProductRequest(
            "Basmati Rice Premium",
            null,
            new BigDecimal("249.00"),
            null,
            null,
            "1 kg",
            category.getId(),
            true);
    call(put("/api/v1/manage/products/" + productId), vendorUser, update)
        .andExpect(jsonPath("$.data.name").value("Basmati Rice Premium"))
        .andExpect(jsonPath("$.data.discountPrice").doesNotExist());
    call(get("/api/v1/manage/products"), vendorUser, null)
        .andExpect(jsonPath("$.data.totalElements").value(1));

    // Another vendor can neither see nor change this product.
    User otherVendor = data.vendor(VendorStatus.APPROVED).getUser();
    call(get("/api/v1/manage/products/" + productId), otherVendor, null)
        .andExpect(status().isNotFound());
    call(
            put("/api/v1/manage/inventory/products/" + productId),
            otherVendor,
            new InventoryUpdateRequest(1, 0, "X"))
        .andExpect(status().isNotFound());

    call(delete("/api/v1/manage/products/" + productId + "/images/" + imageId), vendorUser, null)
        .andExpect(status().isOk());
    call(delete("/api/v1/manage/products/" + productId), vendorUser, null)
        .andExpect(status().isOk());
    call(get("/api/v1/products/" + productId), null, null).andExpect(status().isNotFound());
  }

  @Test
  void adminDecidesOnVendors() throws Exception {
    Vendor pending = data.vendor(VendorStatus.PENDING);
    call(get("/api/v1/admin/vendors?status=PENDING"), admin, null)
        .andExpect(jsonPath("$.data.totalElements").value(1));
    call(
            post("/api/v1/admin/vendors/" + pending.getId() + "/reject"),
            admin,
            new VendorDecisionRequest("GST number does not match"))
        .andExpect(jsonPath("$.data.status").value("REJECTED"))
        .andExpect(jsonPath("$.data.rejectionReason").value("GST number does not match"));
    call(
            post("/api/v1/admin/vendors/" + pending.getId() + "/suspend"),
            admin,
            new VendorDecisionRequest("x"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.errorCode").value("INVALID_STATE_TRANSITION"));

    Product product = data.product(category, vendor, "50.00", 3);
    call(
            post("/api/v1/admin/vendors/" + vendor.getId() + "/suspend"),
            admin,
            new VendorDecisionRequest("Complaints"))
        .andExpect(jsonPath("$.data.status").value("SUSPENDED"));
    call(get("/api/v1/products/" + product.getId()), null, null).andExpect(status().isNotFound());
    call(get("/api/v1/admin/vendors/" + vendor.getId()), admin, null)
        .andExpect(jsonPath("$.data.shopName").value(vendor.getShopName()));

    call(delete("/api/v1/admin/vendors/" + vendor.getId()), admin, null).andExpect(status().isOk());
    assertThat(
            jdbc.queryForObject(
                "select enabled from users where id = ?", Boolean.class, vendor.getUser().getId()))
        .isFalse();
    call(get("/api/v1/admin/vendors/999999"), admin, null).andExpect(status().isNotFound());
  }

  @Test
  void adminManagesCouponsAndCustomersSeeActiveOnes() throws Exception {
    CouponRequest request =
        new CouponRequest(
            "MONSOON15",
            "15% off",
            DiscountType.PERCENTAGE,
            new BigDecimal("15"),
            new BigDecimal("300"),
            new BigDecimal("120"),
            Instant.now().plus(7, ChronoUnit.DAYS),
            2,
            100,
            true);
    long id =
        idFrom(
            call(post("/api/v1/admin/coupons"), admin, request)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.code").value("MONSOON15")),
            "/id");
    call(post("/api/v1/admin/coupons"), admin, request).andExpect(status().isConflict());
    CouponRequest tooMuch =
        new CouponRequest(
            "BAD",
            null,
            DiscountType.PERCENTAGE,
            new BigDecimal("150"),
            BigDecimal.ZERO,
            null,
            Instant.now().plus(1, ChronoUnit.DAYS),
            1,
            null,
            true);
    call(post("/api/v1/admin/coupons"), admin, tooMuch).andExpect(status().isBadRequest());

    User customer = data.user(UserRole.USER);
    call(get("/api/v1/coupons"), customer, null)
        .andExpect(jsonPath("$.data.length()").value(1))
        .andExpect(jsonPath("$.data[0].code").value("MONSOON15"));
    call(get("/api/v1/admin/coupons/" + id), admin, null)
        .andExpect(jsonPath("$.data.perUserLimit").value(2));
    call(get("/api/v1/admin/coupons"), admin, null)
        .andExpect(jsonPath("$.data.totalElements").value(1));
    call(delete("/api/v1/admin/coupons/" + id), admin, null).andExpect(status().isOk());
    call(get("/api/v1/coupons"), customer, null).andExpect(jsonPath("$.data.length()").value(0));
  }
}
