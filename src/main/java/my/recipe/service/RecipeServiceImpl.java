package my.recipe.service;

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
import my.recipe.specification.RecipeSpecification;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@Transactional
public class RecipeServiceImpl implements RecipeService {

    private final RecipeRepository recipeRepository;
    private final UserRepository userRepository;
    private final RecipeMapper recipeMapper;
    private final Counter recipesCreatedCounter;
    private final Counter recipesDeletedCounter;
    private final Timer recipeSearchTimer;

    private static final String UPLOAD_DIR = "uploads/recipe-images";

    public RecipeServiceImpl(RecipeRepository recipeRepository,
                             UserRepository userRepository,
                             RecipeMapper recipeMapper,
                             MeterRegistry meterRegistry) {
        this.recipeRepository = recipeRepository;
        this.userRepository = userRepository;
        this.recipeMapper = recipeMapper;
        this.recipesCreatedCounter = Counter.builder("recipes.created")
                .description("Number of recipes created")
                .register(meterRegistry);
        this.recipesDeletedCounter = Counter.builder("recipes.deleted")
                .description("Number of recipes deleted")
                .register(meterRegistry);
        this.recipeSearchTimer = Timer.builder("recipes.search.duration")
                .description("Duration of recipe search operations")
                .register(meterRegistry);
    }

    @Override
    public RecipeResponse createRecipe(RecipeRequest request, String username) {
        User owner = findUserByUsername(username);

        Recipe recipe = recipeMapper.toEntity(request);
        recipe.setOwner(owner);

        Set<Ingredient> ingredients = request.getIngredients().stream()
                .map(ing -> Ingredient.builder()
                        .name(ing.getName().toLowerCase().trim())
                        .amount(ing.getAmount())
                        .unit(ing.getUnit() != null ? ing.getUnit().trim() : null)
                        .recipe(recipe)
                        .build())
                .collect(Collectors.toSet());
        recipe.setIngredients(ingredients);

        Recipe saved = recipeRepository.save(recipe);
        recipesCreatedCounter.increment();
        log.info("Recipe created: id={}, name={}, owner={}", saved.getId(), saved.getName(), username);

        return recipeMapper.toResponse(saved, username);
    }

    @Override
    @Transactional(readOnly = true)
    public RecipeResponse getRecipeById(Long id, String username) {
        Recipe recipe = findRecipeById(id);
        return recipeMapper.toResponse(recipe, username);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RecipeResponse> getAllRecipes(RecipeFilterRequest filter,
                                              Pageable pageable, String username) {
        return recipeSearchTimer.record(() -> {
            Specification<Recipe> spec = Specification.allOf();

            if (filter != null) {
                spec = addFilterSpecs(spec, filter);
            }

            return recipeRepository.findAll(spec, pageable)
                    .map(recipe -> recipeMapper.toResponse(recipe, username));
        });
    }

    @Override
    public RecipeResponse updateRecipe(Long id, RecipeRequest request, String username) {
        User user = findUserByUsername(username);
        Recipe recipe = findRecipeById(id);

        if (!isOwner(recipe, user)) {
            throw new RecipeOwnershipException(id);
        }

        recipe.setName(request.getName());
        recipe.setVegetarian(request.getVegetarian());
        recipe.setServings(request.getServings());
        recipe.setInstructions(request.getInstructions());

        recipe.getIngredients().clear();
        request.getIngredients().stream()
                .map(ing -> Ingredient.builder()
                        .name(ing.getName().toLowerCase().trim())
                        .amount(ing.getAmount())
                        .unit(ing.getUnit() != null ? ing.getUnit().trim() : null)
                        .recipe(recipe)
                        .build())
                .forEach(recipe.getIngredients()::add);

        Recipe saved = recipeRepository.save(recipe);
        log.info("Recipe updated: id={}, by={}", saved.getId(), username);

        return recipeMapper.toResponse(saved, username);
    }

    @Override
    public void deleteRecipe(Long id, String username) {
        User user = findUserByUsername(username);
        Recipe recipe = findRecipeById(id);

        if (!isOwner(recipe, user)) {
            throw new RecipeOwnershipException(id);
        }

        recipeRepository.delete(recipe);
        recipesDeletedCounter.increment();
        log.info("Recipe deleted: id={}, by={}", id, username);
    }

    @Override
    public RecipeResponse uploadImage(Long id, MultipartFile file, String username) {
        User user = findUserByUsername(username);
        Recipe recipe = findRecipeById(id);

        if (!isOwner(recipe, user)) {
            throw new RecipeOwnershipException(id);
        }

        String imagePath = saveImage(file, id);
        recipe.setImagePath(imagePath);
        Recipe saved = recipeRepository.save(recipe);
        log.info("Image uploaded for recipe: id={}, by={}", id, username);

        return recipeMapper.toResponse(saved, username);
    }

    private String saveImage(MultipartFile file, Long recipeId) {
        try {
            Path uploadPath = Paths.get(UPLOAD_DIR);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            String originalFilename = file.getOriginalFilename();
            String extension = "";
            if (originalFilename != null && originalFilename.contains(".")) {
                extension = originalFilename.substring(originalFilename.lastIndexOf("."));
            }

            String filename = recipeId + "_" + UUID.randomUUID() + extension;
            Path filePath = uploadPath.resolve(filename);
            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

            return filePath.toString();
        } catch (IOException e) {
            throw new RuntimeException("Failed to store image file", e);
        }
    }

    private Specification<Recipe> addFilterSpecs(Specification<Recipe> spec,
                                                  RecipeFilterRequest filter) {
        Specification<Recipe> vegSpec = RecipeSpecification.isVegetarian(filter.getVegetarian());
        if (vegSpec != null) spec = spec.and(vegSpec);

        Specification<Recipe> servingsSpec = RecipeSpecification.hasServings(filter.getServings());
        if (servingsSpec != null) spec = spec.and(servingsSpec);

        Specification<Recipe> includeSpec = RecipeSpecification
                .includesIngredients(filter.getIncludeIngredients());
        if (includeSpec != null) spec = spec.and(includeSpec);

        Specification<Recipe> excludeSpec = RecipeSpecification
                .excludesIngredients(filter.getExcludeIngredients());
        if (excludeSpec != null) spec = spec.and(excludeSpec);

        Specification<Recipe> instructionSpec = RecipeSpecification
                .instructionContains(filter.getInstructionSearch());
        if (instructionSpec != null) spec = spec.and(instructionSpec);

        return spec;
    }

    private User findUserByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new UserNotFoundException(username));
    }

    private Recipe findRecipeById(Long id) {
        return recipeRepository.findById(id)
                .orElseThrow(() -> new RecipeNotFoundException(id));
    }

    private boolean isOwner(Recipe recipe, User user) {
        return recipe.getOwner().getId().equals(user.getId());
    }
}
