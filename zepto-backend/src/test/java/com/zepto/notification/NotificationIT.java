package com.zepto.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.zepto.support.IntegrationTest;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.vendor.dto.VendorDecisionRequest;
import com.zepto.vendor.entity.Vendor;
import com.zepto.vendor.entity.VendorStatus;
import jakarta.mail.internet.MimeMessage;
import java.time.Duration;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

/** Emails are sent after commit through SMTP (GreenMail on port 3025). */
class NotificationIT extends IntegrationTest {

  @RegisterExtension
  static final GreenMailExtension MAIL =
      new GreenMailExtension(ServerSetupTest.SMTP)
          .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication());

  @Test
  void vendorIsEmailedWhenApproved() throws Exception {
    User admin = data.user(UserRole.ADMIN);
    Vendor vendor = data.vendor(VendorStatus.PENDING);

    call(post("/api/v1/admin/vendors/" + vendor.getId() + "/approve"), admin, null)
        .andExpect(status().isOk());

    MimeMessage message = awaitMessageTo(vendor.getUser().getEmail());
    assertThat(message.getSubject()).isEqualTo("Your Zepto seller account is approved");
    assertThat(GreenMailUtil.getBody(message)).contains(vendor.getShopName());
  }

  @Test
  void rejectionEmailCarriesTheReason() throws Exception {
    User admin = data.user(UserRole.ADMIN);
    Vendor vendor = data.vendor(VendorStatus.PENDING);

    call(
            post("/api/v1/admin/vendors/" + vendor.getId() + "/reject"),
            admin,
            new VendorDecisionRequest("Documents unreadable"))
        .andExpect(status().isOk());

    assertThat(GreenMailUtil.getBody(awaitMessageTo(vendor.getUser().getEmail())))
        .contains("Documents unreadable");
  }

  /**
   * Waits for a message to one recipient. Other tests of the shared context may still have mail in
   * flight, so messages are matched by recipient rather than counted.
   */
  private static MimeMessage awaitMessageTo(String email) {
    return await()
        .atMost(Duration.ofSeconds(15))
        .until(
            () -> {
              for (MimeMessage m : MAIL.getReceivedMessages()) {
                if (GreenMailUtil.getAddressList(m.getAllRecipients()).contains(email)) {
                  return m;
                }
              }
              return null;
            },
            Objects::nonNull);
  }
}
