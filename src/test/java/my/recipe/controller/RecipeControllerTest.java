package my.recipe.controller;

import my.recipe.dto.*;
import my.recipe.exception.GlobalExceptionHandler;
import my.recipe.exception.RecipeNotFoundException;
import my.recipe.exception.RecipeOwnershipException;
import my.recipe.security.CustomUserDetailsService;
import my.recipe.security.JwtTokenProvider;
import my.recipe.service.RecipeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(RecipeController.class)
@Import(GlobalExceptionHandler.class)
class RecipeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private RecipeService recipeService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    private final RecipeResponse sampleResponse = RecipeResponse.builder()
            .id(1L).name("Pasta").vegetarian(true).servings(4)
            .ingredients(List.of(
                    IngredientResponse.builder().name("pasta").amount(200.0).unit("g").build(),
                    IngredientResponse.builder().name("tomato").amount(3.0).unit("pieces").build()))
            .instructions("Boil pasta").ownerUsername("testuser")
            .editable(true)
            .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
            .build();

    private RecipeRequest validRequest() {
        return RecipeRequest.builder()
                .name("Pasta").vegetarian(true).servings(4)
                .ingredients(List.of(
                        IngredientRequest.builder().name("pasta").amount(200.0).unit("g").build(),
                        IngredientRequest.builder().name("tomato").amount(3.0).unit("pieces").build()))
                .instructions("Boil pasta").build();
    }

    @Nested
    @DisplayName("POST /api/v1/recipes")
    class CreateRecipeEndpoint {

        @Test
        @WithMockUser(username = "testuser")
        @DisplayName("should create recipe and return 201")
        void shouldCreateRecipe() throws Exception {
            when(recipeService.createRecipe(any(RecipeRequest.class), eq("testuser")))
                    .thenReturn(sampleResponse);

            mockMvc.perform(post("/api/v1/recipes")
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(validRequest())))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.name").value("Pasta"));
        }

        @Test
        @WithMockUser(username = "testuser")
        @DisplayName("should return 400 for invalid request")
        void shouldReturn400ForInvalidRequest() throws Exception {
            RecipeRequest request = RecipeRequest.builder().build();

            mockMvc.perform(post("/api/v1/recipes")
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 401 for unauthenticated user")
        void shouldReturn401() throws Exception {
            mockMvc.perform(post("/api/v1/recipes")
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(validRequest())))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("GET /api/v1/recipes/{id}")
    class GetRecipeByIdEndpoint {

        @Test
        @WithMockUser(username = "testuser")
        @DisplayName("should return recipe")
        void shouldReturnRecipe() throws Exception {
            when(recipeService.getRecipeById(1L, "testuser")).thenReturn(sampleResponse);

            mockMvc.perform(get("/api/v1/recipes/1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.name").value("Pasta"));
        }

        @Test
        @WithMockUser(username = "testuser")
        @DisplayName("should return 404 when recipe not found")
        void shouldReturn404() throws Exception {
            when(recipeService.getRecipeById(99L, "testuser"))
                    .thenThrow(new RecipeNotFoundException(99L));

            mockMvc.perform(get("/api/v1/recipes/99"))
                    .andExpect(status().isNotFound());
        }

        @Test
        @WithMockUser(username = "testuser")
        @DisplayName("should return 403 when access denied")
        void shouldReturn403() throws Exception {
            when(recipeService.getRecipeById(1L, "testuser"))
                    .thenThrow(new RecipeOwnershipException(1L));

            mockMvc.perform(get("/api/v1/recipes/1"))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("GET /api/v1/recipes")
    class GetAllRecipesEndpoint {

        @Test
        @WithMockUser(username = "testuser")
        @DisplayName("should return page of recipes")
        void shouldReturnRecipes() throws Exception {
            Page<RecipeResponse> page = new PageImpl<>(List.of(sampleResponse),
                    PageRequest.of(0, 20), 1);

            when(recipeService.getAllRecipes(any(), any(), eq("testuser")))
                    .thenReturn(page);

            mockMvc.perform(get("/api/v1/recipes"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isArray())
                    .andExpect(jsonPath("$.content[0].name").value("Pasta"))
                    .andExpect(jsonPath("$.totalElements").value(1));
        }

        @Test
        @WithMockUser(username = "testuser")
        @DisplayName("should accept filter parameters")
        void shouldAcceptFilterParams() throws Exception {
            Page<RecipeResponse> page = new PageImpl<>(List.of(), PageRequest.of(0, 20), 0);

            when(recipeService.getAllRecipes(any(), any(), eq("testuser")))
                    .thenReturn(page);

            mockMvc.perform(get("/api/v1/recipes")
                            .param("vegetarian", "true")
                            .param("servings", "4")
                            .param("includeIngredients", "pasta,tomato")
                            .param("excludeIngredients", "meat")
                            .param("instructionSearch", "boil"))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("PUT /api/v1/recipes/{id}")
    class UpdateRecipeEndpoint {

        @Test
        @WithMockUser(username = "testuser")
        @DisplayName("should update recipe and return 200")
        void shouldUpdateRecipe() throws Exception {
            when(recipeService.updateRecipe(eq(1L), any(RecipeRequest.class), eq("testuser")))
                    .thenReturn(sampleResponse);

            mockMvc.perform(put("/api/v1/recipes/1")
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(validRequest())))
                    .andExpect(status().isOk());
        }

        @Test
        @WithMockUser(username = "testuser")
        @DisplayName("should return 403 when non-owner updates")
        void shouldReturn403WhenNotOwner() throws Exception {
            when(recipeService.updateRecipe(eq(1L), any(RecipeRequest.class), eq("testuser")))
                    .thenThrow(new RecipeOwnershipException(1L));

            mockMvc.perform(put("/api/v1/recipes/1")
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(validRequest())))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("DELETE /api/v1/recipes/{id}")
    class DeleteRecipeEndpoint {

        @Test
        @WithMockUser(username = "testuser")
        @DisplayName("should delete recipe and return 204")
        void shouldDeleteRecipe() throws Exception {
            doNothing().when(recipeService).deleteRecipe(1L, "testuser");

            mockMvc.perform(delete("/api/v1/recipes/1")
                            .with(csrf()))
                    .andExpect(status().isNoContent());
        }

        @Test
        @WithMockUser(username = "testuser")
        @DisplayName("should return 403 when non-owner deletes")
        void shouldReturn403WhenNotOwner() throws Exception {
            doThrow(new RecipeOwnershipException(1L))
                    .when(recipeService).deleteRecipe(1L, "testuser");

            mockMvc.perform(delete("/api/v1/recipes/1")
                            .with(csrf()))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("POST /api/v1/recipes/{id}/image")
    class ImageUploadEndpoint {

        @Test
        @WithMockUser(username = "testuser")
        @DisplayName("should upload image and return 200")
        void shouldUploadImage() throws Exception {
            RecipeResponse responseWithImage = RecipeResponse.builder()
                    .id(1L).name("Pasta").vegetarian(true).servings(4)
                    .imageUrl("uploads/recipe-images/1_uuid.jpg")
                    .ownerUsername("testuser").editable(true).build();

            when(recipeService.uploadImage(eq(1L), any(), eq("testuser")))
                    .thenReturn(responseWithImage);

            MockMultipartFile file = new MockMultipartFile(
                    "file", "test.jpg", MediaType.IMAGE_JPEG_VALUE, "image-data".getBytes());

            mockMvc.perform(multipart("/api/v1/recipes/1/image")
                            .file(file)
                            .with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.imageUrl").value("uploads/recipe-images/1_uuid.jpg"));
        }

        @Test
        @WithMockUser(username = "testuser")
        @DisplayName("should return 403 when non-owner uploads image")
        void shouldReturn403WhenNotOwner() throws Exception {
            when(recipeService.uploadImage(eq(1L), any(), eq("testuser")))
                    .thenThrow(new RecipeOwnershipException(1L));

            MockMultipartFile file = new MockMultipartFile(
                    "file", "test.jpg", MediaType.IMAGE_JPEG_VALUE, "image-data".getBytes());

            mockMvc.perform(multipart("/api/v1/recipes/1/image")
                            .file(file)
                            .with(csrf()))
                    .andExpect(status().isForbidden());
        }
    }
}
