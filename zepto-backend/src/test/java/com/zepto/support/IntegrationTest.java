package com.zepto.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zepto.payment.gateway.PaymentGateway;
import com.zepto.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Base class of integration tests: the whole application on a real MySQL (Testcontainers) with
 * Flyway migrations, driven through MockMvc. Only the Razorpay gateway is mocked.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({MySqlTestContainer.class, TestDataFactory.class})
public abstract class IntegrationTest {

  @Autowired protected MockMvc mvc;
  @Autowired protected ObjectMapper json;
  @Autowired protected JdbcTemplate jdbc;
  @Autowired protected TestDataFactory data;

  @MockitoBean protected PaymentGateway paymentGateway;

  /** Starts every test from empty tables. */
  @BeforeEach
  void cleanDatabase() {
    DatabaseCleaner.clean(jdbc);
  }

  /**
   * Serialises a request body.
   *
   * @param body the body
   * @return JSON
   * @throws Exception on serialisation failure
   */
  protected String toJson(Object body) throws Exception {
    return json.writeValueAsString(body);
  }

  /**
   * Performs a request as a user, with an optional JSON body.
   *
   * @param request the request
   * @param user the caller, or {@code null} for an anonymous call
   * @param body JSON body, or {@code null}
   * @return the result
   * @throws Exception on failure
   */
  protected ResultActions call(MockHttpServletRequestBuilder request, User user, Object body)
      throws Exception {
    if (user != null) {
      request.header("Authorization", data.bearer(user));
    }
    if (body != null) {
      request.contentType(MediaType.APPLICATION_JSON).content(toJson(body));
    }
    return mvc.perform(request);
  }

  /**
   * Reads a numeric id from a JSON response.
   *
   * @param result the result
   * @param path JSON pointer, for example {@code /id}
   * @return the id
   * @throws Exception on failure
   */
  protected long idFrom(ResultActions result, String path) throws Exception {
    return json.readTree(result.andReturn().getResponse().getContentAsString())
        .path("data")
        .at(path)
        .asLong();
  }
}
