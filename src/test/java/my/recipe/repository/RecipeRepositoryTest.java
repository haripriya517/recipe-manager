package my.recipe.repository;

import my.recipe.model.Ingredient;
import my.recipe.model.Recipe;
import my.recipe.model.User;
import my.recipe.specification.RecipeSpecification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@Testcontainers
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RecipeRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private RecipeRepository recipeRepository;

    private User user1;
    private User user2;
    private Recipe veggieRecipe;
    private Recipe meatRecipe;

    @BeforeEach
    void setUp() {
        user1 = User.builder().username("user1").password("encoded").roles("ROLE_USER").build();
        entityManager.persist(user1);

        user2 = User.builder().username("user2").password("encoded").roles("ROLE_USER").build();
        entityManager.persist(user2);

        veggieRecipe = Recipe.builder()
                .name("Garden Salad")
                .vegetarian(true)
                .servings(2)
                .instructions("Wash vegetables. Chop and mix. Add olive oil dressing.")
                .owner(user1)
                .ingredients(new HashSet<>())
                .build();
        entityManager.persist(veggieRecipe);

        Ingredient lettuce = Ingredient.builder().name("lettuce").recipe(veggieRecipe).build();
        Ingredient tomato = Ingredient.builder().name("tomato").recipe(veggieRecipe).build();
        entityManager.persist(lettuce);
        entityManager.persist(tomato);
        veggieRecipe.getIngredients().addAll(Set.of(lettuce, tomato));

        meatRecipe = Recipe.builder()
                .name("Spaghetti Carbonara")
                .vegetarian(false)
                .servings(4)
                .instructions("Cook spaghetti. Fry bacon. Mix eggs and parmesan. Combine all.")
                .owner(user1)
                .ingredients(new HashSet<>())
                .build();
        entityManager.persist(meatRecipe);

        Ingredient spaghetti = Ingredient.builder().name("spaghetti").recipe(meatRecipe).build();
        Ingredient bacon = Ingredient.builder().name("bacon").recipe(meatRecipe).build();
        entityManager.persist(spaghetti);
        entityManager.persist(bacon);
        meatRecipe.getIngredients().addAll(Set.of(spaghetti, bacon));

        entityManager.flush();
    }

    @Test
    @DisplayName("Flyway migration should run — tables exist and data persists")
    void flywayMigrationShouldRun() {
        List<Recipe> all = recipeRepository.findAll();
        assertThat(all).hasSize(2);
    }

    @Test
    @DisplayName("should filter by vegetarian using specification")
    void shouldFilterByVegetarian() {
        Specification<Recipe> spec = RecipeSpecification.isVegetarian(true);
        List<Recipe> result = recipeRepository.findAll(spec);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Garden Salad");
    }

    @Test
    @DisplayName("should filter by servings using specification")
    void shouldFilterByServings() {
        Specification<Recipe> spec = RecipeSpecification.hasServings(4);
        List<Recipe> result = recipeRepository.findAll(spec);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Spaghetti Carbonara");
    }

    @Test
    @DisplayName("should filter by including ingredients")
    void shouldFilterByIncludingIngredients() {
        Specification<Recipe> spec = RecipeSpecification.includesIngredients(List.of("tomato"));
        List<Recipe> result = recipeRepository.findAll(spec);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Garden Salad");
    }

    @Test
    @DisplayName("should filter by excluding ingredients")
    void shouldFilterByExcludingIngredients() {
        Specification<Recipe> spec = RecipeSpecification.excludesIngredients(List.of("bacon"));
        List<Recipe> result = recipeRepository.findAll(spec);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Garden Salad");
    }

    @Test
    @DisplayName("should filter by instruction text search")
    void shouldFilterByInstructionSearch() {
        Specification<Recipe> spec = RecipeSpecification.instructionContains("olive oil");
        List<Recipe> result = recipeRepository.findAll(spec);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Garden Salad");
    }

    @Test
    @DisplayName("should filter by belongsToUser")
    void shouldFilterByOwner() {
        Specification<Recipe> spec = RecipeSpecification.belongsToUser(user1.getId());
        List<Recipe> result = recipeRepository.findAll(spec);

        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("belongsToUser should return empty for user with no recipes")
    void shouldReturnEmptyForUserWithNoRecipes() {
        Specification<Recipe> spec = RecipeSpecification.belongsToUser(user2.getId());
        List<Recipe> result = recipeRepository.findAll(spec);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("should combine multiple specifications")
    void shouldCombineSpecs() {
        Specification<Recipe> spec = Specification
                .where(RecipeSpecification.belongsToUser(user1.getId()))
                .and(RecipeSpecification.isVegetarian(true))
                .and(RecipeSpecification.hasServings(2));

        List<Recipe> result = recipeRepository.findAll(spec);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Garden Salad");
    }

    @Test
    @DisplayName("should support pagination with specifications")
    void shouldSupportPaginationWithSpecs() {
        Specification<Recipe> spec = RecipeSpecification.belongsToUser(user1.getId());
        Page<Recipe> page = recipeRepository.findAll(spec, PageRequest.of(0, 1));

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getTotalPages()).isEqualTo(2);
    }

    @Test
    @DisplayName("should find recipe by id")
    void shouldFindById() {
        assertThat(recipeRepository.findById(veggieRecipe.getId())).isPresent();
    }

    @Test
    @DisplayName("should return empty for non-existent id")
    void shouldReturnEmptyForNonExistent() {
        assertThat(recipeRepository.findById(99999L)).isEmpty();
    }

    @Test
    @DisplayName("should delete recipe and cascade to ingredients")
    void shouldDeleteRecipeWithCascade() {
        recipeRepository.delete(veggieRecipe);
        entityManager.flush();

        assertThat(recipeRepository.findById(veggieRecipe.getId())).isEmpty();
        assertThat(recipeRepository.findAll()).hasSize(1);
    }
}
