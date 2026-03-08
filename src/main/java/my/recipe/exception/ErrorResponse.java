package my.recipe.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Standard error response")
public class ErrorResponse {

    @Schema(description = "Timestamp of the error", example = "2026-03-08T10:15:30")
    private LocalDateTime timestamp;

    @Schema(description = "HTTP status code", example = "404")
    private int status;

    @Schema(description = "HTTP error reason phrase", example = "Not Found")
    private String error;

    @Schema(description = "Human-readable error message", example = "Recipe not found with id: 99")
    private String message;

    @Schema(description = "Request path that triggered the error", example = "/api/v1/recipes/99")
    private String path;

    @Schema(description = "Field-level validation errors (present only for 400 responses)")
    private Map<String, String> validationErrors;
}
