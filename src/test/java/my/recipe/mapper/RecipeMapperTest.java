package my.recipe.mapper;

import my.recipe.dto.IngredientResponse;
import my.recipe.dto.RecipeRequest;
import my.recipe.dto.RecipeResponse;
import my.recipe.model.Ingredient;
import my.recipe.model.Recipe;
import my.recipe.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;

class RecipeMapperTest {

    private RecipeMapper recipeMapper;

    @BeforeEach
    void setUp() {
        recipeMapper = new RecipeMapperImpl();
    }

    private User owner() {
        return User.builder().id(1L).username("owner").password("encoded").build();
    }

    private Recipe sampleRecipe() {
        User own = owner();
        Set<Ingredient> ingredients = new HashSet<>();
        Recipe recipe = Recipe.builder()
                .id(1L).name("Pasta").vegetarian(true).servings(4)
                .instructions("Boil pasta").owner(own)
                .ingredients(ingredients)
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();
        Ingredient i1 = Ingredient.builder().id(1L).name("pasta").amount(200.0).unit("g").recipe(recipe).build();
        Ingredient i2 = Ingredient.builder().id(2L).name("tomato").amount(3.0).unit("pieces").recipe(recipe).build();
        ingredients.add(i1);
        ingredients.add(i2);
        return recipe;
    }

    @Test
    @DisplayName("should map RecipeRequest to Recipe entity")
    void shouldMapRequestToEntity() {
        RecipeRequest request = RecipeRequest.builder()
                .name("Pasta").vegetarian(true).servings(4)
                .instructions("Boil pasta").build();

        Recipe entity = recipeMapper.toEntity(request);

        assertThat(entity.getName()).isEqualTo("Pasta");
        assertThat(entity.getVegetarian()).isTrue();
        assertThat(entity.getServings()).isEqualTo(4);
        assertThat(entity.getInstructions()).isEqualTo("Boil pasta");
        assertThat(entity.getId()).isNull();
        assertThat(entity.getOwner()).isNull();
        assertThat(entity.getIngredients()).isEmpty();
    }

    @Test
    @DisplayName("should map Recipe entity to RecipeResponse for owner (editable=true)")
    void shouldMapEntityToResponseForOwner() {
        Recipe recipe = sampleRecipe();

        RecipeResponse response = recipeMapper.toResponse(recipe, "owner");

        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getName()).isEqualTo("Pasta");
        assertThat(response.getVegetarian()).isTrue();
        assertThat(response.getServings()).isEqualTo(4);
        assertThat(response.getOwnerUsername()).isEqualTo("owner");
        assertThat(response.getEditable()).isTrue();
        assertThat(response.getIngredients()).hasSize(2);
    }

    @Test
    @DisplayName("should map Recipe entity to RecipeResponse for other user (editable=false)")
    void shouldMapEntityToResponseForOtherUser() {
        Recipe recipe = sampleRecipe();

        RecipeResponse response = recipeMapper.toResponse(recipe, "otheruser");

        assertThat(response.getEditable()).isFalse();
        assertThat(response.getOwnerUsername()).isEqualTo("owner");
    }

    @Test
    @DisplayName("should sort ingredients alphabetically")
    void shouldSortIngredients() {
        Recipe recipe = sampleRecipe();
        Ingredient zIngredient = Ingredient.builder().id(3L).name("zucchini").amount(1.0).unit("pieces").recipe(recipe).build();
        Ingredient aIngredient = Ingredient.builder().id(4L).name("avocado").amount(2.0).unit("pieces").recipe(recipe).build();
        recipe.getIngredients().add(zIngredient);
        recipe.getIngredients().add(aIngredient);

        RecipeResponse response = recipeMapper.toResponse(recipe, "owner");

        List<IngredientResponse> ingredients = response.getIngredients();
        assertThat(ingredients).extracting(IngredientResponse::getName).isSorted();
    }

    @Test
    @DisplayName("should include amount and unit in ingredient response")
    void shouldIncludeAmountAndUnit() {
        Recipe recipe = sampleRecipe();

        RecipeResponse response = recipeMapper.toResponse(recipe, "owner");

        List<IngredientResponse> ingredients = response.getIngredients();
        IngredientResponse pasta = ingredients.stream()
                .filter(i -> "pasta".equals(i.getName())).findFirst().orElseThrow();
        assertThat(pasta.getAmount()).isEqualTo(200.0);
        assertThat(pasta.getUnit()).isEqualTo("g");
    }

    @Test
    @DisplayName("should handle null ingredients")
    void shouldHandleNullIngredients() {
        List<IngredientResponse> result = recipeMapper.ingredientsToResponseList(null);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("should handle empty ingredients")
    void shouldHandleEmptyIngredients() {
        List<IngredientResponse> result = recipeMapper.ingredientsToResponseList(new HashSet<>());

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("should include imageUrl when recipe has image")
    void shouldIncludeImageUrl() {
        Recipe recipe = sampleRecipe();
        recipe.setImagePath("uploads/recipe-images/1_uuid.jpg");

        RecipeResponse response = recipeMapper.toResponse(recipe, "owner");

        assertThat(response.getImageUrl()).isEqualTo("uploads/recipe-images/1_uuid.jpg");
    }

    @Test
    @DisplayName("should handle null owner gracefully")
    void shouldHandleNullOwner() {
        Recipe recipe = Recipe.builder()
                .id(1L).name("Orphan Recipe").vegetarian(false).servings(1)
                .instructions("No owner").owner(null)
                .ingredients(new HashSet<>())
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();

        RecipeResponse response = recipeMapper.toResponse(recipe, "anyuser");

        assertThat(response.getOwnerUsername()).isNull();
        assertThat(response.getEditable()).isFalse();
    }
}
