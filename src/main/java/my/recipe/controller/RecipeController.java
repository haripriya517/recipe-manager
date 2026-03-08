package my.recipe.controller;

import my.recipe.dto.RecipeFilterRequest;
import my.recipe.dto.RecipeRequest;
import my.recipe.dto.RecipeResponse;
import my.recipe.exception.ErrorResponse;
import my.recipe.service.RecipeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/recipes")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Recipes", description = "Recipe management operations")
public class RecipeController {

    private final RecipeService recipeService;

    @PostMapping
    @Operation(summary = "Create a new recipe",
            description = "Create a recipe owned by the authenticated user. Requires a valid JWT token.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Recipe created successfully",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = RecipeResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request body",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized – missing or invalid JWT",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<RecipeResponse> createRecipe(
            @Valid @RequestBody RecipeRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        RecipeResponse response = recipeService.createRecipe(request, userDetails.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a recipe by ID",
            description = "Returns a recipe. All authenticated users can read any recipe (read-only for non-owners).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Recipe found",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = RecipeResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized – missing or invalid JWT",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Recipe not found",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<RecipeResponse> getRecipeById(
            @Parameter(description = "ID of the recipe to retrieve", required = true, example = "1")
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(recipeService.getRecipeById(id, userDetails.getUsername()));
    }

    @GetMapping
    @Operation(summary = "Search recipes",
            description = "List all recipes with optional filters. Supports pagination via page, size, and sort query parameters. All recipes are visible to all authenticated users.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Page of recipes returned"),
            @ApiResponse(responseCode = "401", description = "Unauthorized – missing or invalid JWT",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<Page<RecipeResponse>> getAllRecipes(
            @Parameter(description = "Filter by vegetarian", example = "true")
            @RequestParam(required = false) Boolean vegetarian,
            @Parameter(description = "Filter by exact number of servings", example = "4")
            @RequestParam(required = false) Integer servings,
            @Parameter(description = "Include recipes with ALL of these ingredients", example = "pasta,cheese")
            @RequestParam(required = false) List<String> includeIngredients,
            @Parameter(description = "Exclude recipes containing ANY of these ingredients", example = "salmon")
            @RequestParam(required = false) List<String> excludeIngredients,
            @Parameter(description = "Search within instructions (case-insensitive)", example = "oven")
            @RequestParam(required = false) String instructionSearch,
            @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal UserDetails userDetails) {

        RecipeFilterRequest filter = RecipeFilterRequest.builder()
                .vegetarian(vegetarian)
                .servings(servings)
                .includeIngredients(includeIngredients)
                .excludeIngredients(excludeIngredients)
                .instructionSearch(instructionSearch)
                .build();

        return ResponseEntity.ok(recipeService.getAllRecipes(filter, pageable, userDetails.getUsername()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a recipe",
            description = "Update a recipe. Only the owner can edit their own recipes.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Recipe updated",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = RecipeResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request body",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized – missing or invalid JWT",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Access denied – not the owner",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Recipe not found",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<RecipeResponse> updateRecipe(
            @Parameter(description = "ID of the recipe to update", required = true, example = "1")
            @PathVariable Long id,
            @Valid @RequestBody RecipeRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(recipeService.updateRecipe(id, request, userDetails.getUsername()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a recipe",
            description = "Delete a recipe. Only the recipe owner can delete it.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Recipe deleted",
                    content = @Content),
            @ApiResponse(responseCode = "401", description = "Unauthorized – missing or invalid JWT",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Access denied – not the owner",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Recipe not found",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<Void> deleteRecipe(
            @Parameter(description = "ID of the recipe to delete", required = true, example = "1")
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        recipeService.deleteRecipe(id, userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload recipe image",
            description = "Upload an image for a recipe. Only the owner can upload images. Accepted formats: JPEG, PNG, GIF.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Image uploaded successfully",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = RecipeResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid file",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized – missing or invalid JWT",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Access denied – not the owner",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Recipe not found",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<RecipeResponse> uploadImage(
            @Parameter(description = "ID of the recipe to attach the image to", required = true, example = "1")
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(recipeService.uploadImage(id, file, userDetails.getUsername()));
    }
}
