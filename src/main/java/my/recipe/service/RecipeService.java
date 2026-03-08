package my.recipe.service;

import my.recipe.dto.RecipeFilterRequest;
import my.recipe.dto.RecipeRequest;
import my.recipe.dto.RecipeResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

public interface RecipeService {

    RecipeResponse createRecipe(RecipeRequest request, String username);

    RecipeResponse getRecipeById(Long id, String username);

    Page<RecipeResponse> getAllRecipes(RecipeFilterRequest filter, Pageable pageable, String username);

    RecipeResponse updateRecipe(Long id, RecipeRequest request, String username);

    void deleteRecipe(Long id, String username);

    RecipeResponse uploadImage(Long id, MultipartFile file, String username);
}
