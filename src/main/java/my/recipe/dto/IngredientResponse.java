package my.recipe.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Ingredient details in a recipe response")
public class IngredientResponse {

    @Schema(description = "Name of the ingredient", example = "spaghetti")
    private String name;

    @Schema(description = "Quantity of the ingredient", example = "200.0")
    private Double amount;

    @Schema(description = "Unit of measurement", example = "grams")
    private String unit;
}
