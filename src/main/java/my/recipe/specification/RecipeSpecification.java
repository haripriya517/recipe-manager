package my.recipe.specification;

import my.recipe.model.Ingredient;
import my.recipe.model.Recipe;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

public final class RecipeSpecification {

    private RecipeSpecification() {
    }

    public static Specification<Recipe> isVegetarian(Boolean vegetarian) {
        if (vegetarian == null) return null;
        return (root, query, cb) -> cb.equal(root.get("vegetarian"), vegetarian);
    }

    public static Specification<Recipe> hasServings(Integer servings) {
        if (servings == null) return null;
        return (root, query, cb) -> cb.equal(root.get("servings"), servings);
    }

    public static Specification<Recipe> includesIngredients(List<String> ingredients) {
        if (ingredients == null || ingredients.isEmpty()) return null;

        Specification<Recipe> spec = Specification.allOf();
        for (String ingredientName : ingredients) {
            spec = spec.and((root, query, cb) -> {
                Subquery<Long> subquery = query.subquery(Long.class);
                Root<Recipe> subRoot = subquery.correlate(root);
                Join<Recipe, Ingredient> ingredientJoin = subRoot.join("ingredients");
                subquery.select(cb.literal(1L))
                        .where(cb.equal(
                                cb.lower(ingredientJoin.get("name")),
                                ingredientName.toLowerCase().trim()));
                return cb.exists(subquery);
            });
        }
        return spec;
    }

    public static Specification<Recipe> excludesIngredients(List<String> ingredients) {
        if (ingredients == null || ingredients.isEmpty()) return null;

        return (root, query, cb) -> {
            Subquery<Long> subquery = query.subquery(Long.class);
            Root<Recipe> subRoot = subquery.correlate(root);
            Join<Recipe, Ingredient> ingredientJoin = subRoot.join("ingredients");
            subquery.select(cb.literal(1L))
                    .where(cb.lower(ingredientJoin.get("name"))
                            .in(ingredients.stream()
                                    .map(i -> i.toLowerCase().trim())
                                    .toList()));
            return cb.not(cb.exists(subquery));
        };
    }

    public static Specification<Recipe> instructionContains(String searchText) {
        if (searchText == null || searchText.isBlank()) return null;
        return (root, query, cb) ->
                cb.like(cb.lower(root.get("instructions")),
                        "%" + searchText.toLowerCase().trim() + "%");
    }

    public static Specification<Recipe> belongsToUser(Long userId) {
        if (userId == null) return null;
        return (root, query, cb) -> cb.equal(root.get("owner").get("id"), userId);
    }
}
