package my.recipe.mapper;

import my.recipe.dto.IngredientResponse;
import my.recipe.dto.RecipeRequest;
import my.recipe.dto.RecipeResponse;
import my.recipe.model.Ingredient;
import my.recipe.model.Recipe;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Mapper(componentModel = "spring")
public interface RecipeMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "owner", ignore = true)
    @Mapping(target = "ingredients", ignore = true)
    @Mapping(target = "imagePath", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    Recipe toEntity(RecipeRequest request);

    default RecipeResponse toResponse(Recipe recipe, String currentUsername) {
        boolean isOwner = recipe.getOwner() != null
                && recipe.getOwner().getUsername().equals(currentUsername);

        return RecipeResponse.builder()
                .id(recipe.getId())
                .name(recipe.getName())
                .vegetarian(recipe.getVegetarian())
                .servings(recipe.getServings())
                .ingredients(ingredientsToResponseList(recipe.getIngredients()))
                .instructions(recipe.getInstructions())
                .ownerUsername(recipe.getOwner() != null ? recipe.getOwner().getUsername() : null)
                .imageUrl(recipe.getImagePath())
                .editable(isOwner)
                .createdAt(recipe.getCreatedAt())
                .updatedAt(recipe.getUpdatedAt())
                .build();
    }

    default List<IngredientResponse> ingredientsToResponseList(Set<Ingredient> ingredients) {
        if (ingredients == null) {
            return List.of();
        }
        return ingredients.stream()
                .map(i -> IngredientResponse.builder()
                        .name(i.getName())
                        .amount(i.getAmount())
                        .unit(i.getUnit())
                        .build())
                .sorted((a, b) -> a.getName().compareTo(b.getName()))
                .collect(Collectors.toList());
    }
}
