package my.recipe.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Filter criteria for searching recipes")
public class RecipeFilterRequest {

    @Schema(description = "Filter by vegetarian flag", example = "true")
    private Boolean vegetarian;

    @Schema(description = "Filter by exact number of servings", example = "4")
    private Integer servings;

    @Schema(description = "Include recipes that contain ALL of these ingredients", example = "[\"pasta\", \"cheese\"]")
    private List<String> includeIngredients;

    @Schema(description = "Exclude recipes that contain ANY of these ingredients", example = "[\"salmon\"]")
    private List<String> excludeIngredients;

    @Schema(description = "Full-text search within instructions (case-insensitive)", example = "oven")
    private String instructionSearch;
}
