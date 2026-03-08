package my.recipe.dto;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request payload for creating or updating a recipe")
public class RecipeRequest {

    @NotBlank(message = "Recipe name is required")
    @Size(max = 200, message = "Recipe name must not exceed 200 characters")
    @Schema(description = "Name of the recipe", example = "Spaghetti Carbonara", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @NotNull(message = "Vegetarian flag is required")
    @Schema(description = "Whether the recipe is vegetarian", example = "false", requiredMode = Schema.RequiredMode.REQUIRED)
    private Boolean vegetarian;

    @NotNull(message = "Number of servings is required")
    @Min(value = 1, message = "Servings must be at least 1")
    @Max(value = 1000, message = "Servings must not exceed 1000")
    @Schema(description = "Number of servings the recipe makes", example = "4", minimum = "1", maximum = "1000", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer servings;

    @NotEmpty(message = "At least one ingredient is required")
    @Size(max = 100, message = "A recipe cannot have more than 100 ingredients")
    @Valid
    @ArraySchema(schema = @Schema(implementation = IngredientRequest.class), minItems = 1, maxItems = 100)
    private List<IngredientRequest> ingredients;

    @NotBlank(message = "Instructions are required")
    @Size(max = 10000, message = "Instructions must not exceed 10000 characters")
    @Schema(description = "Cooking instructions", example = "Boil pasta. Fry pancetta. Mix eggs and cheese. Combine all.", requiredMode = Schema.RequiredMode.REQUIRED)
    private String instructions;
}
