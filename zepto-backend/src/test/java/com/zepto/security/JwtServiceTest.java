package com.zepto.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zepto.user.entity.UserRole;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.IncorrectClaimException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link JwtService} token creation and parsing. */
class JwtServiceTest {

  private static final byte[] KEY = "0123456789abcdef0123456789abcdef0123".getBytes();
  private static final String SECRET = Base64.getEncoder().encodeToString(KEY);
  private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

  private static JwtProperties props(String secret, String audience) {
    return new JwtProperties(
        secret, "zepto-backend", audience, Duration.ofMinutes(15), Duration.ofDays(7));
  }

  private static JwtService service(Instant now, String audience) {
    return new JwtService(props(SECRET, audience), Clock.fixed(now, ZoneOffset.UTC));
  }

  @Test
  void issuesAndParsesTokens() {
    JwtService jwt = service(NOW, "zepto-web");
    String token = jwt.generateAccessToken(42L, "a@example.com", UserRole.VENDOR);
    AuthenticatedUser user = jwt.parseAccessToken(token);
    assertThat(user.id()).isEqualTo(42L);
    assertThat(user.email()).isEqualTo("a@example.com");
    assertThat(user.role()).isEqualTo(UserRole.VENDOR);
    assertThat(jwt.accessTokenTtlSeconds()).isEqualTo(900);
  }

  @Test
  void rejectsExpiredTokensAndWrongAudience() {
    String token = service(NOW, "zepto-web").generateAccessToken(1L, "a@x.com", UserRole.USER);
    assertThatThrownBy(
            () -> service(NOW.plus(Duration.ofMinutes(16)), "zepto-web").parseAccessToken(token))
        .isInstanceOf(ExpiredJwtException.class);
    assertThatThrownBy(() -> service(NOW, "other-app").parseAccessToken(token))
        .isInstanceOf(IncorrectClaimException.class);
  }

  @Test
  void rejectsTokensWithMissingOrBadClaims() {
    JwtService jwt = service(NOW, "zepto-web");
    String noRole = sign(Jwts.builder().subject("1").claim("email", "a@x.com"));
    assertThatThrownBy(() -> jwt.parseAccessToken(noRole)).isInstanceOf(JwtException.class);
    String badRole =
        sign(Jwts.builder().subject("1").claim("email", "a@x.com").claim("role", "ROOT"));
    assertThatThrownBy(() -> jwt.parseAccessToken(badRole))
        .isInstanceOf(JwtException.class)
        .hasMessageContaining("invalid subject or role");
    String badSubject =
        sign(Jwts.builder().subject("abc").claim("email", "a").claim("role", "USER"));
    assertThatThrownBy(() -> jwt.parseAccessToken(badSubject)).isInstanceOf(JwtException.class);
  }

  @Test
  void refusesWeakOrMalformedSecrets() {
    Clock clock = Clock.systemUTC();
    assertThatThrownBy(() -> new JwtService(props("not base64 !!", "a"), clock))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Base64");
    String shortKey = Base64.getEncoder().encodeToString(new byte[16]);
    assertThatThrownBy(() -> new JwtService(props(shortKey, "a"), clock))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("256 bits");
  }

  @Test
  void principalHelpers() {
    AuthenticatedUser admin = new AuthenticatedUser(1L, "root@example.com", UserRole.ADMIN);
    assertThat(admin.isAdmin()).isTrue();
    assertThat(admin.getName()).isEqualTo("root@example.com");
    assertThat(admin.authorities()).extracting(Object::toString).containsExactly("ROLE_ADMIN");
    assertThat(admin.toString()).doesNotContain("root@example.com");
    assertThat(new AuthenticatedUser(2L, "u@x.com", UserRole.USER).isAdmin()).isFalse();
  }

  @Test
  void tokenHasherProducesRandomTokensAndStableHashes() {
    String a = TokenHasher.newToken();
    assertThat(a).hasSize(43).isNotEqualTo(TokenHasher.newToken());
    assertThat(TokenHasher.sha256("abc"))
        .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
  }

  private static String sign(io.jsonwebtoken.JwtBuilder builder) {
    return builder
        .issuer("zepto-backend")
        .audience()
        .add("zepto-web")
        .and()
        .expiration(Date.from(NOW.plusSeconds(60)))
        .signWith(Keys.hmacShaKeyFor(KEY))
        .compact();
  }
}
