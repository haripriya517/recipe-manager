package my.recipe.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Date;

import static org.assertj.core.api.Assertions.*;

class JwtTokenProviderTest {

    private JwtTokenProvider jwtTokenProvider;
    private static final String SECRET = "my-super-secret-key-for-jwt-token-generation-min-256-bits-long!";
    private static final long EXPIRATION_MS = 3600000;

    @BeforeEach
    void setUp() {
        jwtTokenProvider = new JwtTokenProvider(SECRET, EXPIRATION_MS);
    }

    @Test
    @DisplayName("should generate token from Authentication")
    void shouldGenerateTokenFromAuthentication() {
        User userDetails = new User("testuser", "password", Collections.emptyList());
        Authentication auth = new UsernamePasswordAuthenticationToken(userDetails, null);

        String token = jwtTokenProvider.generateToken(auth);

        assertThat(token).isNotNull().isNotEmpty();
    }

    @Test
    @DisplayName("should generate token from username")
    void shouldGenerateTokenFromUsername() {
        String token = jwtTokenProvider.generateToken("testuser");

        assertThat(token).isNotNull().isNotEmpty();
    }

    @Test
    @DisplayName("should extract username from token")
    void shouldExtractUsername() {
        String token = jwtTokenProvider.generateToken("testuser");

        String username = jwtTokenProvider.getUsernameFromToken(token);

        assertThat(username).isEqualTo("testuser");
    }

    @Test
    @DisplayName("should validate valid token")
    void shouldValidateValidToken() {
        String token = jwtTokenProvider.generateToken("testuser");

        assertThat(jwtTokenProvider.validateToken(token)).isTrue();
    }

    @Test
    @DisplayName("should reject malformed token")
    void shouldRejectMalformedToken() {
        assertThat(jwtTokenProvider.validateToken("invalid.token.here")).isFalse();
    }

    @Test
    @DisplayName("should reject expired token")
    void shouldRejectExpiredToken() {
        JwtTokenProvider shortLivedProvider = new JwtTokenProvider(SECRET, -1000);
        String token = shortLivedProvider.generateToken("testuser");

        assertThat(jwtTokenProvider.validateToken(token)).isFalse();
    }

    @Test
    @DisplayName("should reject token with wrong signature")
    void shouldRejectWrongSignature() {
        String differentSecret = "another-secret-key-for-jwt-that-is-long-enough-for-hmac-sha256!";
        SecretKey wrongKey = Keys.hmacShaKeyFor(differentSecret.getBytes(StandardCharsets.UTF_8));

        String token = Jwts.builder()
                .subject("testuser")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(wrongKey)
                .compact();

        assertThat(jwtTokenProvider.validateToken(token)).isFalse();
    }

    @Test
    @DisplayName("should reject empty token")
    void shouldRejectEmptyToken() {
        assertThat(jwtTokenProvider.validateToken("")).isFalse();
    }

    @Test
    @DisplayName("should reject null token")
    void shouldRejectNullToken() {
        assertThat(jwtTokenProvider.validateToken(null)).isFalse();
    }
}
