package com.zepto.analytics.controller;

import static com.zepto.support.Principals.as;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zepto.analytics.dto.AdminOverview;
import com.zepto.analytics.dto.DailySales;
import com.zepto.analytics.dto.DateRange;
import com.zepto.analytics.dto.SalesSummary;
import com.zepto.analytics.dto.TopProduct;
import com.zepto.analytics.dto.VendorOverview;
import com.zepto.analytics.service.AnalyticsService;
import com.zepto.support.ControllerTest;
import com.zepto.support.Principals;
import com.zepto.user.entity.UserRole;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Web slices of the analytics controllers. */
@ControllerTest({AdminAnalyticsController.class, VendorAnalyticsController.class})
class AnalyticsControllersTest {

  @Autowired private MockMvc mvc;
  @MockitoBean private AnalyticsService service;

  @Test
  void adminDashboards() throws Exception {
    DateRange january = new DateRange(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-01-31"));
    given(service.adminOverview(january))
        .willReturn(
            new AdminOverview(
                new SalesSummary(BigDecimal.TEN, 1, BigDecimal.TEN, 2), 3, 0, 0, 0, List.of()));
    given(service.dailySales(isNull(), any()))
        .willReturn(List.of(new DailySales(LocalDate.parse("2026-01-01"), BigDecimal.ONE, 1)));
    given(service.topProducts(isNull(), any(), eq(5)))
        .willReturn(List.of(new TopProduct(1L, "Milk", 3, BigDecimal.TEN)));
    mvc.perform(
            get("/api/v1/admin/analytics/overview?from=2026-01-01&to=2026-01-31")
                .with(as(UserRole.ADMIN)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.customers").value(3));
    mvc.perform(get("/api/v1/admin/analytics/sales").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data[0].orders").value(1));
    mvc.perform(get("/api/v1/admin/analytics/top-products?limit=5").with(as(UserRole.ADMIN)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data[0].name").doesNotExist());
    mvc.perform(get("/api/v1/admin/analytics/top-products?limit=500").with(as(UserRole.ADMIN)))
        .andExpect(status().isBadRequest());
    mvc.perform(
            get("/api/v1/admin/analytics/overview?from=2026-02-01&to=2026-01-01")
                .with(as(UserRole.ADMIN)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
  }

  @Test
  void vendorDashboards() throws Exception {
    given(service.vendorOverview(eq(Principals.ID), any()))
        .willReturn(
            new VendorOverview(
                new SalesSummary(BigDecimal.TEN, 1, BigDecimal.TEN, 2), 1, 0, List.of()));
    given(service.dailySales(eq(Principals.ID), any())).willReturn(List.of());
    given(service.topProducts(eq(Principals.ID), any(), anyInt())).willReturn(List.of());
    mvc.perform(get("/api/v1/vendors/me/analytics/overview").with(as(UserRole.VENDOR)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.lowStockProducts").value(1));
    mvc.perform(get("/api/v1/vendors/me/analytics/sales?from=2026-01-01").with(as(UserRole.VENDOR)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(get("/api/v1/vendors/me/analytics/top-products").with(as(UserRole.VENDOR)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
    mvc.perform(get("/api/v1/vendors/me/analytics/overview").with(as(UserRole.ADMIN)))
        .andExpect(status().isForbidden());
  }
}
