package my.recipe.specification;

import my.recipe.model.Recipe;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class RecipeSpecificationTest {

    @Nested
    @DisplayName("isVegetarian")
    class IsVegetarianSpec {

        @Test
        @DisplayName("should return null when vegetarian is null")
        void shouldReturnNullWhenNull() {
            assertThat(RecipeSpecification.isVegetarian(null)).isNull();
        }

        @Test
        @DisplayName("should return non-null specification when vegetarian is true")
        void shouldReturnSpecWhenTrue() {
            Specification<Recipe> spec = RecipeSpecification.isVegetarian(true);
            assertThat(spec).isNotNull();
        }

        @Test
        @DisplayName("should return non-null specification when vegetarian is false")
        void shouldReturnSpecWhenFalse() {
            Specification<Recipe> spec = RecipeSpecification.isVegetarian(false);
            assertThat(spec).isNotNull();
        }
    }

    @Nested
    @DisplayName("hasServings")
    class HasServingsSpec {

        @Test
        @DisplayName("should return null when servings is null")
        void shouldReturnNullWhenNull() {
            assertThat(RecipeSpecification.hasServings(null)).isNull();
        }

        @Test
        @DisplayName("should return non-null specification when servings is provided")
        void shouldReturnSpecWhenProvided() {
            Specification<Recipe> spec = RecipeSpecification.hasServings(4);
            assertThat(spec).isNotNull();
        }
    }

    @Nested
    @DisplayName("includesIngredients")
    class IncludesIngredientsSpec {

        @Test
        @DisplayName("should return null when ingredients is null")
        void shouldReturnNullWhenNull() {
            assertThat(RecipeSpecification.includesIngredients(null)).isNull();
        }

        @Test
        @DisplayName("should return null when ingredients is empty")
        void shouldReturnNullWhenEmpty() {
            assertThat(RecipeSpecification.includesIngredients(Collections.emptyList())).isNull();
        }

        @Test
        @DisplayName("should return non-null specification when ingredients provided")
        void shouldReturnSpecWhenProvided() {
            Specification<Recipe> spec = RecipeSpecification.includesIngredients(
                    List.of("pasta", "tomato"));
            assertThat(spec).isNotNull();
        }
    }

    @Nested
    @DisplayName("excludesIngredients")
    class ExcludesIngredientsSpec {

        @Test
        @DisplayName("should return null when ingredients is null")
        void shouldReturnNullWhenNull() {
            assertThat(RecipeSpecification.excludesIngredients(null)).isNull();
        }

        @Test
        @DisplayName("should return null when ingredients is empty")
        void shouldReturnNullWhenEmpty() {
            assertThat(RecipeSpecification.excludesIngredients(Collections.emptyList())).isNull();
        }

        @Test
        @DisplayName("should return non-null specification when ingredients provided")
        void shouldReturnSpecWhenProvided() {
            Specification<Recipe> spec = RecipeSpecification.excludesIngredients(
                    List.of("meat"));
            assertThat(spec).isNotNull();
        }
    }

    @Nested
    @DisplayName("instructionContains")
    class InstructionContainsSpec {

        @Test
        @DisplayName("should return null when searchText is null")
        void shouldReturnNullWhenNull() {
            assertThat(RecipeSpecification.instructionContains(null)).isNull();
        }

        @Test
        @DisplayName("should return null when searchText is blank")
        void shouldReturnNullWhenBlank() {
            assertThat(RecipeSpecification.instructionContains("   ")).isNull();
        }

        @Test
        @DisplayName("should return non-null specification when searchText provided")
        void shouldReturnSpecWhenProvided() {
            Specification<Recipe> spec = RecipeSpecification.instructionContains("oven");
            assertThat(spec).isNotNull();
        }
    }

    @Nested
    @DisplayName("belongsToUser")
    class BelongsToUserSpec {

        @Test
        @DisplayName("should return null when userId is null")
        void shouldReturnNullWhenNull() {
            assertThat(RecipeSpecification.belongsToUser(null)).isNull();
        }

        @Test
        @DisplayName("should return non-null specification when userId provided")
        void shouldReturnSpecWhenProvided() {
            Specification<Recipe> spec = RecipeSpecification.belongsToUser(1L);
            assertThat(spec).isNotNull();
        }
    }
}
