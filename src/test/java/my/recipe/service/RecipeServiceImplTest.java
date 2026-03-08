package my.recipe.service;

import my.recipe.dto.IngredientRequest;
import my.recipe.dto.IngredientResponse;
import my.recipe.dto.RecipeFilterRequest;
import my.recipe.dto.RecipeRequest;
import my.recipe.dto.RecipeResponse;
import my.recipe.exception.RecipeNotFoundException;
import my.recipe.exception.RecipeOwnershipException;
import my.recipe.exception.UserNotFoundException;
import my.recipe.mapper.RecipeMapper;
import my.recipe.model.Ingredient;
import my.recipe.model.Recipe;
import my.recipe.model.User;
import my.recipe.repository.RecipeRepository;
import my.recipe.repository.UserRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecipeServiceImplTest {

    @Mock
    private RecipeRepository recipeRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RecipeMapper recipeMapper;

    private RecipeServiceImpl recipeService;

    private User owner;
    private User otherUser;
    private Recipe recipe;
    private RecipeRequest recipeRequest;
    private RecipeResponse recipeResponse;

    @BeforeEach
    void setUp() {
        MeterRegistry meterRegistry = new SimpleMeterRegistry();
        recipeService = new RecipeServiceImpl(
                recipeRepository, userRepository,
                recipeMapper, meterRegistry);

        owner = User.builder().id(1L).username("owner").password("encoded").build();
        otherUser = User.builder().id(2L).username("other").password("encoded").build();

        recipe = Recipe.builder()
                .id(1L)
                .name("Pasta")
                .vegetarian(true)
                .servings(4)
                .instructions("Boil pasta")
                .owner(owner)
                .ingredients(new HashSet<>())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        recipeRequest = RecipeRequest.builder()
                .name("Pasta")
                .vegetarian(true)
                .servings(4)
                .ingredients(List.of(
                        IngredientRequest.builder().name("pasta").amount(200.0).unit("g").build(),
                        IngredientRequest.builder().name("tomato").amount(3.0).unit("pieces").build()))
                .instructions("Boil pasta")
                .build();

        recipeResponse = RecipeResponse.builder()
                .id(1L)
                .name("Pasta")
                .vegetarian(true)
                .servings(4)
                .ingredients(List.of(
                        IngredientResponse.builder().name("pasta").amount(200.0).unit("g").build(),
                        IngredientResponse.builder().name("tomato").amount(3.0).unit("pieces").build()))
                .instructions("Boil pasta")
                .ownerUsername("owner")
                .editable(true)
                .build();
    }

    @Nested
    @DisplayName("createRecipe")
    class CreateRecipeTests {

        @Test
        @DisplayName("should create recipe successfully")
        void shouldCreateRecipeSuccessfully() {
            when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
            when(recipeMapper.toEntity(recipeRequest)).thenReturn(recipe);
            when(recipeRepository.save(any(Recipe.class))).thenReturn(recipe);
            when(recipeMapper.toResponse(recipe, "owner")).thenReturn(recipeResponse);

            RecipeResponse result = recipeService.createRecipe(recipeRequest, "owner");

            assertThat(result).isEqualTo(recipeResponse);
            verify(recipeRepository).save(any(Recipe.class));

            ArgumentCaptor<Recipe> captor = ArgumentCaptor.forClass(Recipe.class);
            verify(recipeRepository).save(captor.capture());
            Recipe savedRecipe = captor.getValue();
            assertThat(savedRecipe.getOwner()).isEqualTo(owner);
        }

        @Test
        @DisplayName("should throw UserNotFoundException when user not found")
        void shouldThrowWhenUserNotFound() {
            when(userRepository.findByUsername("unknown")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> recipeService.createRecipe(recipeRequest, "unknown"))
                    .isInstanceOf(UserNotFoundException.class);
        }

        @Test
        @DisplayName("should set ingredients with lowercase names")
        void shouldSetIngredientsLowercase() {
            RecipeRequest req = RecipeRequest.builder()
                    .name("Salad")
                    .vegetarian(true)
                    .servings(2)
                    .ingredients(List.of(
                            IngredientRequest.builder().name("LETTUCE").amount(1.0).unit("head").build(),
                            IngredientRequest.builder().name(" Tomato ").amount(2.0).unit("pieces").build()))
                    .instructions("Mix")
                    .build();

            Recipe entity = Recipe.builder()
                    .id(2L).name("Salad").vegetarian(true).servings(2)
                    .instructions("Mix").owner(owner)
                    .ingredients(new HashSet<>())
                    .build();

            when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
            when(recipeMapper.toEntity(req)).thenReturn(entity);
            when(recipeRepository.save(any(Recipe.class))).thenReturn(entity);
            when(recipeMapper.toResponse(any(Recipe.class), eq("owner"))).thenReturn(recipeResponse);

            recipeService.createRecipe(req, "owner");

            ArgumentCaptor<Recipe> captor = ArgumentCaptor.forClass(Recipe.class);
            verify(recipeRepository).save(captor.capture());
            Set<Ingredient> ingredients = captor.getValue().getIngredients();
            assertThat(ingredients).extracting(Ingredient::getName)
                    .containsExactlyInAnyOrder("lettuce", "tomato");
        }
    }

    @Nested
    @DisplayName("getRecipeById")
    class GetRecipeByIdTests {

        @Test
        @DisplayName("should return recipe when user is owner")
        void shouldReturnRecipeForOwner() {
            when(recipeRepository.findById(1L)).thenReturn(Optional.of(recipe));
            when(recipeMapper.toResponse(recipe, "owner")).thenReturn(recipeResponse);

            RecipeResponse result = recipeService.getRecipeById(1L, "owner");

            assertThat(result).isEqualTo(recipeResponse);
        }

        @Test
        @DisplayName("should return recipe for non-owner (read-only)")
        void shouldReturnRecipeForNonOwner() {
            RecipeResponse readOnlyResponse = RecipeResponse.builder()
                    .id(1L).name("Pasta").vegetarian(true).servings(4)
                    .ownerUsername("owner").editable(false).build();

            when(recipeRepository.findById(1L)).thenReturn(Optional.of(recipe));
            when(recipeMapper.toResponse(recipe, "other")).thenReturn(readOnlyResponse);

            RecipeResponse result = recipeService.getRecipeById(1L, "other");

            assertThat(result.getEditable()).isFalse();
        }

        @Test
        @DisplayName("should throw RecipeNotFoundException when recipe not found")
        void shouldThrowWhenRecipeNotFound() {
            when(recipeRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> recipeService.getRecipeById(99L, "owner"))
                    .isInstanceOf(RecipeNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("getAllRecipes")
    class GetAllRecipesTests {

        @Test
        @DisplayName("should return page of recipes")
        void shouldReturnPageOfRecipes() {
            Pageable pageable = PageRequest.of(0, 20);
            Page<Recipe> recipePage = new PageImpl<>(List.of(recipe));

            when(recipeRepository.findAll(any(Specification.class), eq(pageable)))
                    .thenReturn(recipePage);
            when(recipeMapper.toResponse(recipe, "owner")).thenReturn(recipeResponse);

            Page<RecipeResponse> result = recipeService.getAllRecipes(null, pageable, "owner");

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0)).isEqualTo(recipeResponse);
        }

        @Test
        @DisplayName("should apply filters")
        void shouldApplyFilters() {
            Pageable pageable = PageRequest.of(0, 20);
            RecipeFilterRequest filter = RecipeFilterRequest.builder()
                    .vegetarian(true)
                    .servings(4)
                    .includeIngredients(List.of("pasta"))
                    .excludeIngredients(List.of("meat"))
                    .instructionSearch("boil")
                    .build();

            Page<Recipe> recipePage = new PageImpl<>(List.of(recipe));

            when(recipeRepository.findAll(any(Specification.class), eq(pageable)))
                    .thenReturn(recipePage);
            when(recipeMapper.toResponse(recipe, "owner")).thenReturn(recipeResponse);

            Page<RecipeResponse> result = recipeService.getAllRecipes(filter, pageable, "owner");

            assertThat(result.getContent()).hasSize(1);
            verify(recipeRepository).findAll(any(Specification.class), eq(pageable));
        }

        @Test
        @DisplayName("should return empty page when no recipes found")
        void shouldReturnEmptyPage() {
            Pageable pageable = PageRequest.of(0, 20);
            Page<Recipe> emptyPage = new PageImpl<>(List.of());

            when(recipeRepository.findAll(any(Specification.class), eq(pageable)))
                    .thenReturn(emptyPage);

            Page<RecipeResponse> result = recipeService.getAllRecipes(null, pageable, "owner");

            assertThat(result.getContent()).isEmpty();
        }
    }

    @Nested
    @DisplayName("updateRecipe")
    class UpdateRecipeTests {

        @Test
        @DisplayName("should update recipe when user is owner")
        void shouldUpdateAsOwner() {
            when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
            when(recipeRepository.findById(1L)).thenReturn(Optional.of(recipe));
            when(recipeRepository.save(any(Recipe.class))).thenReturn(recipe);
            when(recipeMapper.toResponse(any(Recipe.class), eq("owner"))).thenReturn(recipeResponse);

            RecipeResponse result = recipeService.updateRecipe(1L, recipeRequest, "owner");

            assertThat(result).isEqualTo(recipeResponse);
            verify(recipeRepository).save(any(Recipe.class));
        }

        @Test
        @DisplayName("should throw when user is not owner")
        void shouldThrowWhenNotOwner() {
            when(userRepository.findByUsername("other")).thenReturn(Optional.of(otherUser));
            when(recipeRepository.findById(1L)).thenReturn(Optional.of(recipe));

            assertThatThrownBy(() -> recipeService.updateRecipe(1L, recipeRequest, "other"))
                    .isInstanceOf(RecipeOwnershipException.class);
        }

        @Test
        @DisplayName("should clear and set new ingredients")
        void shouldClearAndSetNewIngredients() {
            Ingredient existingIngredient = Ingredient.builder()
                    .id(1L).name("old").recipe(recipe).build();
            recipe.getIngredients().add(existingIngredient);

            RecipeRequest updateReq = RecipeRequest.builder()
                    .name("Updated Pasta")
                    .vegetarian(false)
                    .servings(2)
                    .ingredients(List.of(
                            IngredientRequest.builder().name("new1").amount(100.0).unit("g").build(),
                            IngredientRequest.builder().name("new2").amount(50.0).unit("ml").build()))
                    .instructions("New instructions")
                    .build();

            when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
            when(recipeRepository.findById(1L)).thenReturn(Optional.of(recipe));
            when(recipeRepository.save(any(Recipe.class))).thenReturn(recipe);
            when(recipeMapper.toResponse(any(Recipe.class), eq("owner"))).thenReturn(recipeResponse);

            recipeService.updateRecipe(1L, updateReq, "owner");

            ArgumentCaptor<Recipe> captor = ArgumentCaptor.forClass(Recipe.class);
            verify(recipeRepository).save(captor.capture());
            Recipe updated = captor.getValue();
            assertThat(updated.getName()).isEqualTo("Updated Pasta");
            assertThat(updated.getVegetarian()).isFalse();
            assertThat(updated.getServings()).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("deleteRecipe")
    class DeleteRecipeTests {

        @Test
        @DisplayName("should delete recipe when user is owner")
        void shouldDeleteAsOwner() {
            when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
            when(recipeRepository.findById(1L)).thenReturn(Optional.of(recipe));

            recipeService.deleteRecipe(1L, "owner");

            verify(recipeRepository).delete(recipe);
        }

        @Test
        @DisplayName("should throw when user is not owner")
        void shouldThrowWhenNotOwner() {
            when(userRepository.findByUsername("other")).thenReturn(Optional.of(otherUser));
            when(recipeRepository.findById(1L)).thenReturn(Optional.of(recipe));

            assertThatThrownBy(() -> recipeService.deleteRecipe(1L, "other"))
                    .isInstanceOf(RecipeOwnershipException.class);

            verify(recipeRepository, never()).delete(any(Recipe.class));
        }

        @Test
        @DisplayName("should throw when recipe not found")
        void shouldThrowWhenRecipeNotFound() {
            when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
            when(recipeRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> recipeService.deleteRecipe(99L, "owner"))
                    .isInstanceOf(RecipeNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("uploadImage")
    class UploadImageTests {

        @Test
        @DisplayName("should upload image with extension")
        void shouldUploadImageWithExtension() throws Exception {
            org.springframework.mock.web.MockMultipartFile file =
                    new org.springframework.mock.web.MockMultipartFile(
                            "image", "photo.jpg", "image/jpeg", "fake-image".getBytes());

            when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
            when(recipeRepository.findById(1L)).thenReturn(Optional.of(recipe));
            when(recipeRepository.save(any(Recipe.class))).thenReturn(recipe);
            when(recipeMapper.toResponse(any(Recipe.class), eq("owner"))).thenReturn(recipeResponse);

            RecipeResponse result = recipeService.uploadImage(1L, file, "owner");

            assertThat(result).isEqualTo(recipeResponse);
            ArgumentCaptor<Recipe> captor = ArgumentCaptor.forClass(Recipe.class);
            verify(recipeRepository).save(captor.capture());
            assertThat(captor.getValue().getImagePath()).contains(".jpg");
        }

        @Test
        @DisplayName("should upload image without extension")
        void shouldUploadImageWithoutExtension() {
            org.springframework.mock.web.MockMultipartFile file =
                    new org.springframework.mock.web.MockMultipartFile(
                            "image", "photo", "image/jpeg", "fake-image".getBytes());

            when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
            when(recipeRepository.findById(1L)).thenReturn(Optional.of(recipe));
            when(recipeRepository.save(any(Recipe.class))).thenReturn(recipe);
            when(recipeMapper.toResponse(any(Recipe.class), eq("owner"))).thenReturn(recipeResponse);

            recipeService.uploadImage(1L, file, "owner");

            ArgumentCaptor<Recipe> captor = ArgumentCaptor.forClass(Recipe.class);
            verify(recipeRepository).save(captor.capture());
            assertThat(captor.getValue().getImagePath()).doesNotContain(".");
        }

        @Test
        @DisplayName("should upload image with null filename")
        void shouldUploadImageWithNullFilename() {
            org.springframework.mock.web.MockMultipartFile file =
                    new org.springframework.mock.web.MockMultipartFile(
                            "image", null, "image/jpeg", "fake-image".getBytes());

            when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
            when(recipeRepository.findById(1L)).thenReturn(Optional.of(recipe));
            when(recipeRepository.save(any(Recipe.class))).thenReturn(recipe);
            when(recipeMapper.toResponse(any(Recipe.class), eq("owner"))).thenReturn(recipeResponse);

            recipeService.uploadImage(1L, file, "owner");

            verify(recipeRepository).save(any(Recipe.class));
        }

        @Test
        @DisplayName("should throw when user is not owner")
        void shouldThrowWhenNotOwner() {
            org.springframework.mock.web.MockMultipartFile file =
                    new org.springframework.mock.web.MockMultipartFile(
                            "image", "photo.jpg", "image/jpeg", "fake-image".getBytes());

            when(userRepository.findByUsername("other")).thenReturn(Optional.of(otherUser));
            when(recipeRepository.findById(1L)).thenReturn(Optional.of(recipe));

            assertThatThrownBy(() -> recipeService.uploadImage(1L, file, "other"))
                    .isInstanceOf(RecipeOwnershipException.class);
        }
    }

    @Nested
    @DisplayName("createRecipe - edge cases")
    class CreateRecipeEdgeCaseTests {

        @Test
        @DisplayName("should handle null unit in ingredient")
        void shouldHandleNullUnitIngredient() {
            RecipeRequest req = RecipeRequest.builder()
                    .name("Simple Salad")
                    .vegetarian(true)
                    .servings(1)
                    .ingredients(List.of(
                            IngredientRequest.builder().name("lettuce").amount(1.0).unit(null).build()))
                    .instructions("Wash and serve")
                    .build();

            Recipe entity = Recipe.builder()
                    .id(3L).name("Simple Salad").vegetarian(true).servings(1)
                    .instructions("Wash and serve").owner(owner)
                    .ingredients(new HashSet<>())
                    .build();

            when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
            when(recipeMapper.toEntity(req)).thenReturn(entity);
            when(recipeRepository.save(any(Recipe.class))).thenReturn(entity);
            when(recipeMapper.toResponse(any(Recipe.class), eq("owner"))).thenReturn(recipeResponse);

            recipeService.createRecipe(req, "owner");

            ArgumentCaptor<Recipe> captor = ArgumentCaptor.forClass(Recipe.class);
            verify(recipeRepository).save(captor.capture());
            Set<Ingredient> ingredients = captor.getValue().getIngredients();
            assertThat(ingredients).extracting(Ingredient::getUnit).containsNull();
        }
    }

    @Nested
    @DisplayName("getAllRecipes - edge cases")
    class GetAllRecipesEdgeCaseTests {

        @Test
        @DisplayName("should apply partial filters (only vegetarian)")
        void shouldApplyPartialFilters() {
            Pageable pageable = PageRequest.of(0, 20);
            RecipeFilterRequest filter = RecipeFilterRequest.builder()
                    .vegetarian(true)
                    .build();

            Page<Recipe> recipePage = new PageImpl<>(List.of(recipe));

            when(recipeRepository.findAll(any(Specification.class), eq(pageable)))
                    .thenReturn(recipePage);
            when(recipeMapper.toResponse(recipe, "owner")).thenReturn(recipeResponse);

            Page<RecipeResponse> result = recipeService.getAllRecipes(filter, pageable, "owner");

            assertThat(result.getContent()).hasSize(1);
        }
    }
}
