package com.zepto.inventory;

import static org.assertj.core.api.Assertions.assertThat;

import com.zepto.address.dto.AddressRequest;
import com.zepto.address.entity.AddressType;
import com.zepto.address.service.AddressService;
import com.zepto.cart.dto.CartItemRequest;
import com.zepto.cart.service.CartService;
import com.zepto.common.exception.InsufficientStockException;
import com.zepto.order.dto.PlaceOrderRequest;
import com.zepto.order.service.OrderService;
import com.zepto.product.entity.Product;
import com.zepto.support.IntegrationTest;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Many customers ordering the last units at the same moment: the row lock on inventory must let
 * exactly as many orders through as there is stock (ADR 0004).
 */
class InventoryConcurrencyIT extends IntegrationTest {

  private static final int STOCK = 5;
  private static final int CUSTOMERS = 12;

  @Autowired private CartService cartService;
  @Autowired private AddressService addressService;
  @Autowired private OrderService orderService;

  @Test
  void stockIsNeverOversold() throws Exception {
    Product product = data.product(data.category(), null, "10.00", STOCK);
    List<Long> customers = new ArrayList<>();
    List<Long> addresses = new ArrayList<>();
    for (int i = 0; i < CUSTOMERS; i++) {
      User user = data.user(UserRole.USER);
      cartService.addItem(user.getId(), new CartItemRequest(product.getId(), 1));
      addresses.add(
          addressService
              .create(
                  user.getId(),
                  new AddressRequest(
                      "C " + i,
                      "9876543210",
                      "1",
                      "Street",
                      null,
                      "Delhi",
                      "Delhi",
                      "110001",
                      AddressType.HOME,
                      true))
              .id());
      customers.add(user.getId());
    }

    CountDownLatch start = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(CUSTOMERS);
    try {
      List<Future<Boolean>> results = new ArrayList<>();
      for (int i = 0; i < CUSTOMERS; i++) {
        Long customer = customers.get(i);
        Long address = addresses.get(i);
        Callable<Boolean> task =
            () -> {
              start.await();
              try {
                orderService.placeOrder(customer, new PlaceOrderRequest(address, null), null);
                return true;
              } catch (InsufficientStockException ex) {
                return false;
              }
            };
        results.add(pool.submit(task));
      }
      start.countDown();
      int placed = 0;
      for (Future<Boolean> result : results) {
        if (result.get(60, TimeUnit.SECONDS)) {
          placed++;
        }
      }
      assertThat(placed).isEqualTo(STOCK);
    } finally {
      pool.shutdownNow();
    }
    assertThat(jdbc.queryForObject("select reserved_quantity from inventory", Integer.class))
        .isEqualTo(STOCK);
    assertThat(jdbc.queryForObject("select count(*) from orders", Integer.class)).isEqualTo(STOCK);
  }
}
