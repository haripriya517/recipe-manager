package my.recipe;

import my.recipe.dto.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class RecipeIntegrationTest extends AbstractIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    private String baseUrl;
    private static String ownerToken;
    private static String otherToken;
    private static Long recipeId;

    @BeforeEach
    void setUp() {
        baseUrl = "http://localhost:" + port + "/api/v1";
    }

    private HttpHeaders authHeaders(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(token);
        return headers;
    }

    private List<IngredientRequest> sampleIngredients() {
        return List.of(
                IngredientRequest.builder().name("spaghetti").amount(400.0).unit("g").build(),
                IngredientRequest.builder().name("bacon").amount(200.0).unit("g").build(),
                IngredientRequest.builder().name("eggs").amount(3.0).unit("pieces").build(),
                IngredientRequest.builder().name("parmesan").amount(100.0).unit("g").build());
    }

    // ── Authentication ────────────────────────────────────────────

    @Test
    @Order(1)
    @DisplayName("should register owner user")
    void shouldRegisterOwner() {
        AuthRequest request = AuthRequest.builder()
                .username("owner").password("password123").build();

        ResponseEntity<AuthResponse> response = restTemplate.postForEntity(
                baseUrl + "/auth/register", request, AuthResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        ownerToken = response.getBody().getToken();
        assertThat(ownerToken).isNotEmpty();
    }

    @Test
    @Order(2)
    @DisplayName("should register other user")
    void shouldRegisterOther() {
        AuthRequest request = AuthRequest.builder()
                .username("other").password("password123").build();

        ResponseEntity<AuthResponse> response = restTemplate.postForEntity(
                baseUrl + "/auth/register", request, AuthResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        otherToken = response.getBody().getToken();
    }

    @Test
    @Order(3)
    @DisplayName("should reject duplicate registration")
    void shouldRejectDuplicate() {
        AuthRequest request = AuthRequest.builder()
                .username("owner").password("password123").build();

        ResponseEntity<AuthResponse> response = restTemplate.postForEntity(
                baseUrl + "/auth/register", request, AuthResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @Order(4)
    @DisplayName("should login existing user")
    void shouldLogin() {
        AuthRequest request = AuthRequest.builder()
                .username("owner").password("password123").build();

        ResponseEntity<AuthResponse> response = restTemplate.postForEntity(
                baseUrl + "/auth/login", request, AuthResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        ownerToken = response.getBody().getToken();
    }

    // ── CRUD ────────────────────────────────────────────────────────

    @Test
    @Order(10)
    @DisplayName("should create a recipe")
    void shouldCreateRecipe() {
        RecipeRequest request = RecipeRequest.builder()
                .name("Spaghetti Carbonara")
                .vegetarian(false)
                .servings(4)
                .ingredients(sampleIngredients())
                .instructions("Cook spaghetti. Fry bacon. Mix eggs and parmesan. Combine all.")
                .build();

        ResponseEntity<RecipeResponse> response = restTemplate.exchange(
                baseUrl + "/recipes", HttpMethod.POST,
                new HttpEntity<>(request, authHeaders(ownerToken)),
                RecipeResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        recipeId = response.getBody().getId();
        assertThat(recipeId).isNotNull();
        assertThat(response.getBody().getName()).isEqualTo("Spaghetti Carbonara");
        assertThat(response.getBody().getOwnerUsername()).isEqualTo("owner");
    }

    @Test
    @Order(11)
    @DisplayName("should create vegetarian recipe")
    void shouldCreateVegetarianRecipe() {
        RecipeRequest request = RecipeRequest.builder()
                .name("Garden Salad")
                .vegetarian(true)
                .servings(2)
                .ingredients(List.of(
                        IngredientRequest.builder().name("lettuce").amount(1.0).unit("head").build(),
                        IngredientRequest.builder().name("tomato").amount(2.0).unit("pieces").build(),
                        IngredientRequest.builder().name("cucumber").amount(1.0).unit("pieces").build(),
                        IngredientRequest.builder().name("olive oil").amount(30.0).unit("ml").build()))
                .instructions("Wash vegetables. Chop and mix. Add olive oil dressing.")
                .build();

        ResponseEntity<RecipeResponse> response = restTemplate.exchange(
                baseUrl + "/recipes", HttpMethod.POST,
                new HttpEntity<>(request, authHeaders(ownerToken)),
                RecipeResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    @Order(12)
    @DisplayName("should get recipe by id")
    void shouldGetRecipeById() {
        ResponseEntity<RecipeResponse> response = restTemplate.exchange(
                baseUrl + "/recipes/" + recipeId, HttpMethod.GET,
                new HttpEntity<>(authHeaders(ownerToken)),
                RecipeResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getName()).isEqualTo("Spaghetti Carbonara");
    }

    @Test
    @Order(13)
    @DisplayName("should update recipe")
    void shouldUpdateRecipe() {
        RecipeRequest request = RecipeRequest.builder()
                .name("Spaghetti Carbonara (Updated)")
                .vegetarian(false)
                .servings(6)
                .ingredients(List.of(
                        IngredientRequest.builder().name("spaghetti").amount(500.0).unit("g").build(),
                        IngredientRequest.builder().name("pancetta").amount(250.0).unit("g").build(),
                        IngredientRequest.builder().name("eggs").amount(4.0).unit("pieces").build(),
                        IngredientRequest.builder().name("pecorino").amount(150.0).unit("g").build()))
                .instructions("Cook spaghetti al dente. Fry pancetta. Mix eggs and pecorino. Combine.")
                .build();

        ResponseEntity<RecipeResponse> response = restTemplate.exchange(
                baseUrl + "/recipes/" + recipeId, HttpMethod.PUT,
                new HttpEntity<>(request, authHeaders(ownerToken)),
                RecipeResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getName()).isEqualTo("Spaghetti Carbonara (Updated)");
        assertThat(response.getBody().getServings()).isEqualTo(6);
    }

    @Test
    @Order(14)
    @DisplayName("should list all recipes for owner")
    void shouldListRecipes() {
        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/recipes", HttpMethod.GET,
                new HttpEntity<>(authHeaders(ownerToken)),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("Spaghetti Carbonara");
        assertThat(response.getBody()).contains("Garden Salad");
    }

    // ── Filtering ─────────────────────────────────────────────────

    @Test
    @Order(20)
    @DisplayName("should filter by vegetarian=true")
    void shouldFilterVegetarian() {
        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/recipes?vegetarian=true", HttpMethod.GET,
                new HttpEntity<>(authHeaders(ownerToken)),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("Garden Salad");
        assertThat(response.getBody()).doesNotContain("Spaghetti Carbonara");
    }

    @Test
    @Order(21)
    @DisplayName("should filter by servings")
    void shouldFilterByServings() {
        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/recipes?servings=6", HttpMethod.GET,
                new HttpEntity<>(authHeaders(ownerToken)),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("Spaghetti Carbonara");
    }

    @Test
    @Order(22)
    @DisplayName("should filter by including ingredients")
    void shouldFilterIncludeIngredients() {
        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/recipes?includeIngredients=tomato", HttpMethod.GET,
                new HttpEntity<>(authHeaders(ownerToken)),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("Garden Salad");
    }

    @Test
    @Order(23)
    @DisplayName("should filter by excluding ingredients")
    void shouldFilterExcludeIngredients() {
        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/recipes?excludeIngredients=spaghetti", HttpMethod.GET,
                new HttpEntity<>(authHeaders(ownerToken)),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("Garden Salad");
        assertThat(response.getBody()).doesNotContain("Spaghetti Carbonara");
    }

    @Test
    @Order(24)
    @DisplayName("should filter by instruction text search")
    void shouldFilterByInstructionSearch() {
        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/recipes?instructionSearch={search}", HttpMethod.GET,
                new HttpEntity<>(authHeaders(ownerToken)),
                String.class,
                "olive oil");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("Garden Salad");
    }

    @Test
    @Order(25)
    @DisplayName("should combine multiple filters")
    void shouldCombineFilters() {
        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/recipes?vegetarian=true&servings=2&includeIngredients=tomato",
                HttpMethod.GET,
                new HttpEntity<>(authHeaders(ownerToken)),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("Garden Salad");
    }

    // ── Ownership — all users can read, only owner can modify ─────

    @Test
    @Order(30)
    @DisplayName("other user can see all recipes (read-only)")
    void otherCanSeeAllRecipes() {
        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/recipes", HttpMethod.GET,
                new HttpEntity<>(authHeaders(otherToken)),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("Spaghetti Carbonara");
    }

    @Test
    @Order(31)
    @DisplayName("other user can get recipe by id (read-only, editable=false)")
    void otherCanGetRecipeById() {
        ResponseEntity<RecipeResponse> response = restTemplate.exchange(
                baseUrl + "/recipes/" + recipeId, HttpMethod.GET,
                new HttpEntity<>(authHeaders(otherToken)),
                RecipeResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getEditable()).isFalse();
    }

    @Test
    @Order(32)
    @DisplayName("other user should get 403 when updating owner's recipe")
    void otherShouldGet403OnUpdate() {
        RecipeRequest request = RecipeRequest.builder()
                .name("Hacked").vegetarian(true).servings(1)
                .ingredients(List.of(IngredientRequest.builder().name("hack").amount(1.0).unit("unit").build()))
                .instructions("Hack").build();

        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/recipes/" + recipeId, HttpMethod.PUT,
                new HttpEntity<>(request, authHeaders(otherToken)),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @Order(33)
    @DisplayName("other user should get 403 when deleting owner's recipe")
    void otherShouldGet403OnDelete() {
        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/recipes/" + recipeId, HttpMethod.DELETE,
                new HttpEntity<>(authHeaders(otherToken)),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    // ── Validation ────────────────────────────────────────────────

    @Test
    @Order(50)
    @DisplayName("should return 400 for invalid recipe request")
    void shouldReturn400ForInvalidRecipe() {
        RecipeRequest request = RecipeRequest.builder().build();

        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/recipes", HttpMethod.POST,
                new HttpEntity<>(request, authHeaders(ownerToken)),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Order(51)
    @DisplayName("should return 401 for unauthenticated request")
    void shouldReturn401() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/recipes", HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Order(52)
    @DisplayName("should return 404 for non-existent recipe")
    void shouldReturn404() {
        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/recipes/99999", HttpMethod.GET,
                new HttpEntity<>(authHeaders(ownerToken)),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ── Delete ────────────────────────────────────────────────────

    @Test
    @Order(90)
    @DisplayName("should delete recipe")
    void shouldDeleteRecipe() {
        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/recipes/" + recipeId, HttpMethod.DELETE,
                new HttpEntity<>(authHeaders(ownerToken)),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    @Order(91)
    @DisplayName("deleted recipe should return 404")
    void deletedRecipeShouldReturn404() {
        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/recipes/" + recipeId, HttpMethod.GET,
                new HttpEntity<>(authHeaders(ownerToken)),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
