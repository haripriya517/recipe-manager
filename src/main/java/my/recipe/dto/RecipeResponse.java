package my.recipe.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Response payload representing a recipe")
public class RecipeResponse {

    @Schema(description = "Unique recipe identifier", example = "1")
    private Long id;

    @Schema(description = "Name of the recipe", example = "Spaghetti Carbonara")
    private String name;

    @Schema(description = "Whether the recipe is vegetarian", example = "false")
    private Boolean vegetarian;

    @Schema(description = "Number of servings", example = "4")
    private Integer servings;

    @Schema(description = "List of ingredients")
    private List<IngredientResponse> ingredients;

    @Schema(description = "Cooking instructions", example = "Boil pasta. Fry pancetta. Mix eggs and cheese. Combine all.")
    private String instructions;

    @Schema(description = "Username of the recipe owner", example = "chef_john")
    private String ownerUsername;

    @Schema(description = "URL of the recipe image", example = "uploads/recipe-images/1_abc123.jpg")
    private String imageUrl;

    @Schema(description = "Whether the current user can edit this recipe", example = "true")
    private Boolean editable;

    @Schema(description = "Timestamp when the recipe was created", example = "2026-03-08T10:15:30")
    private LocalDateTime createdAt;

    @Schema(description = "Timestamp when the recipe was last updated", example = "2026-03-08T12:30:00")
    private LocalDateTime updatedAt;
}
