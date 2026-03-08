package my.recipe.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;
    private HttpServletRequest request;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
        request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/v1/recipes");
    }

    @Test
    @DisplayName("should handle RecipeNotFoundException with 404")
    void shouldHandleRecipeNotFound() {
        RecipeNotFoundException ex = new RecipeNotFoundException(1L);

        ResponseEntity<ErrorResponse> response = handler.handleRecipeNotFound(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).contains("1");
    }

    @Test
    @DisplayName("should handle UserNotFoundException with 404")
    void shouldHandleUserNotFound() {
        UserNotFoundException ex = new UserNotFoundException("testuser");

        ResponseEntity<ErrorResponse> response = handler.handleUserNotFound(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().getMessage()).contains("testuser");
    }

    @Test
    @DisplayName("should handle RecipeOwnershipException with 403")
    void shouldHandleRecipeOwnership() {
        RecipeOwnershipException ex = new RecipeOwnershipException(1L);

        ResponseEntity<ErrorResponse> response = handler.handleRecipeOwnership(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("should handle BadCredentialsException with 401")
    void shouldHandleBadCredentials() {
        BadCredentialsException ex = new BadCredentialsException("Bad credentials");

        ResponseEntity<ErrorResponse> response = handler.handleAuthentication(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody().getMessage()).isEqualTo("Invalid credentials");
    }

    @Test
    @DisplayName("should handle AccessDeniedException with 403")
    void shouldHandleAccessDenied() {
        AccessDeniedException ex = new AccessDeniedException("Denied");

        ResponseEntity<ErrorResponse> response = handler.handleAccessDenied(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("should handle generic Exception with 500")
    void shouldHandleGenericException() {
        Exception ex = new RuntimeException("Unexpected error");

        ResponseEntity<ErrorResponse> response = handler.handleGeneral(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().getMessage()).isEqualTo("An unexpected error occurred");
    }

    @Test
    @DisplayName("ErrorResponse should contain all fields")
    void errorResponseShouldContainAllFields() {
        RecipeNotFoundException ex = new RecipeNotFoundException(42L);

        ResponseEntity<ErrorResponse> response = handler.handleRecipeNotFound(ex, request);

        ErrorResponse body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getTimestamp()).isNotNull();
        assertThat(body.getStatus()).isEqualTo(404);
        assertThat(body.getError()).isEqualTo("Not Found");
        assertThat(body.getPath()).isEqualTo("/api/v1/recipes");
    }
}
