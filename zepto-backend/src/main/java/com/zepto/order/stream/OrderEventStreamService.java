package com.zepto.order.stream;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Manages active Server-Sent Event (SSE) subscriptions per order and broadcasts live status and
 * payment updates to connected browsers.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderEventStreamService {

  private static final long STREAM_TIMEOUT_MS = Duration.ofMinutes(30).toMillis();

  private final Clock clock;
  private final Map<Long, List<SseEmitter>> subscribers = new ConcurrentHashMap<>();

  /**
   * Opens a new SSE stream for an order and sends an initial {@code connected} event.
   *
   * @param orderId order id to watch
   * @param orderNumber human-readable order number
   * @param currentStatus current order status name
   * @return configured {@link SseEmitter}
   */
  public SseEmitter subscribe(Long orderId, String orderNumber, String currentStatus) {
    SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
    subscribers.computeIfAbsent(orderId, id -> new CopyOnWriteArrayList<>()).add(emitter);

    Runnable cleanup = () -> removeEmitter(orderId, emitter);
    emitter.onCompletion(cleanup);
    emitter.onTimeout(cleanup);
    emitter.onError(ex -> cleanup.run());

    OrderStreamEvent hello =
        new OrderStreamEvent(
            orderId,
            orderNumber,
            "connected",
            currentStatus,
            clock.instant(),
            "Subscribed to live updates for order " + orderNumber);
    sendToEmitter(orderId, emitter, hello);
    return emitter;
  }

  /**
   * Broadcasts an order event to every client currently subscribed to {@code event.orderId()}.
   *
   * @param event the live update to push
   */
  public void publish(OrderStreamEvent event) {
    List<SseEmitter> list = subscribers.get(event.orderId());
    if (list == null || list.isEmpty()) {
      return;
    }
    for (SseEmitter emitter : list) {
      sendToEmitter(event.orderId(), emitter, event);
    }
  }

  /**
   * Returns the number of active subscribers for an order (used in diagnostics and tests).
   *
   * @param orderId order id
   * @return active subscriber count
   */
  public int subscriberCount(Long orderId) {
    List<SseEmitter> list = subscribers.get(orderId);
    return list == null ? 0 : list.size();
  }

  /**
   * Writes one SSE event to an emitter and prunes it if the client disconnected.
   *
   * @param orderId order id
   * @param emitter target emitter
   * @param event payload to send
   */
  private void sendToEmitter(Long orderId, SseEmitter emitter, OrderStreamEvent event) {
    try {
      emitter.send(SseEmitter.event().name(event.eventType()).data(event));
    } catch (IOException | IllegalStateException ex) {
      log.debug("Removing disconnected SSE subscriber for order {}: {}", orderId, ex.getMessage());
      removeEmitter(orderId, emitter);
    }
  }

  /**
   * Removes an emitter and cleans up empty order buckets to prevent memory leaks.
   *
   * @param orderId order id
   * @param emitter emitter to remove
   */
  private void removeEmitter(Long orderId, SseEmitter emitter) {
    subscribers.computeIfPresent(
        orderId,
        (id, list) -> {
          list.remove(emitter);
          return list.isEmpty() ? null : list;
        });
  }
}
