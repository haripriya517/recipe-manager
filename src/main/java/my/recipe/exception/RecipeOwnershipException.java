package my.recipe.exception;

public class RecipeOwnershipException extends RuntimeException {
    public RecipeOwnershipException(String message) {
        super(message);
    }

    public RecipeOwnershipException(Long recipeId) {
        super("You do not have permission to perform this action on recipe with id: " + recipeId);
    }
}
