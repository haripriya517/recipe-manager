package my.recipe.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Ingredient details for a recipe")
public class IngredientRequest {

    @NotBlank(message = "Ingredient name is required")
    @Size(max = 200, message = "Ingredient name must not exceed 200 characters")
    @Schema(description = "Name of the ingredient", example = "spaghetti", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @Schema(description = "Quantity of the ingredient", example = "200.0")
    private Double amount;

    @Size(max = 50, message = "Unit must not exceed 50 characters")
    @Schema(description = "Unit of measurement", example = "grams")
    private String unit;
}
