/**
 * Customer, vendor and partner notifications by email and SMS. Notifications are sent after the
 * business transaction commits, on a background thread, so a mail outage never fails an order.
 */
package com.zepto.notification;
