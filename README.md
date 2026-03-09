# Recipe Manager API

REST API for managing recipes — Spring Boot 3, Java 17, MySQL 8, JWT auth, deployed to Azure AKS via Terraform.

---

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Language | Java 17, Spring Boot 3.5 |
| Database | MySQL 8.0 (Azure Flexible Server in prod) |
| Auth | Spring Security 6 + JWT (JJWT) |
| Migrations | Flyway |
| DTO Mapping | MapStruct + Lombok |
| API Docs | springdoc-openapi (Swagger UI) |
| Monitoring | Micrometer + Prometheus + Grafana + Loki |
| Testing | JUnit 5 + Mockito + Testcontainers |
| Container | Docker (multi-stage build) |
| Orchestration | Kubernetes (AKS) + HPA (auto-scale 2–5 pods) |
| IaC | Terraform |
| CI/CD | GitHub Actions |
| Secrets | Azure Key Vault + CSI driver |
| Registry | Azure Container Registry (ACR) |

---

## Live Deployment

The application is deployed on Azure Kubernetes Service (AKS) and can be accessed at:

| Endpoint | URL |
|----------|-----|
| Web UI | http://20.101.186.108 |
| API | http://20.101.186.108/api/v1/ |
| Swagger UI | http://20.101.186.108/swagger-ui/index.html |
| Grafana | http://20.101.186.108/grafana/ |
| Health | http://20.101.186.108/actuator/health |
| Prometheus | http://20.101.186.108/actuator/prometheus |

---

## Prerequisites

**Local:** Java 17, Docker & Docker Compose, Git

**Azure (additional):** Azure CLI, Terraform ≥ 1.5, kubectl, Helm, Azure subscription

---

## Run Locally

### Option A — Docker Compose (full stack)

```bash
git clone <repo-url> && cd recipe-manager
docker-compose up -d
curl http://localhost:8080/actuator/health   # → {"status":"UP"}
```

| Service | URL |
|---------|-----|
| API | http://localhost:8080/api/v1/ |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Web UI | http://localhost:3001 |
| Grafana | http://localhost:3000 (admin / admin) |
| Prometheus | http://localhost:9090 |

### Option B — From source

```bash
docker-compose up -d mysql                              # start MySQL only
./mvnw package -Dmaven.test.skip=true -Djacoco.skip=true
java -jar target/recipe-manager-1.0.0-SNAPSHOT.jar --spring.profiles.active=dev
```

### Quick API Test

```bash
# Register
curl -s -X POST http://localhost:8080/api/v1/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"username":"chef","password":"secret123"}' | jq
# → returns { "token": "eyJ...", "username": "chef" }

# Create recipe (use the token above)
TOKEN="<paste-token>"
curl -s -X POST http://localhost:8080/api/v1/recipes \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{
    "name": "Pancakes",
    "vegetarian": true,
    "servings": 4,
    "ingredients": [
      {"name": "flour", "amount": 200, "unit": "grams"},
      {"name": "milk", "amount": 300, "unit": "ml"},
      {"name": "egg", "amount": 2, "unit": "pieces"}
    ],
    "instructions": "Mix ingredients. Heat pan. Pour batter. Flip after bubbles."
  }' | jq

# Filter recipes
curl -s "http://localhost:8080/api/v1/recipes?vegetarian=true&includeIngredients=flour&excludeIngredients=butter" \
  -H "Authorization: Bearer $TOKEN" | jq
```

### Run Tests

```bash
./mvnw verify    # unit + integration tests (requires Docker for Testcontainers)
```

A Postman collection is also available at [`postman/Recipe-Manager-API.postman_collection.json`](postman/Recipe-Manager-API.postman_collection.json) for manual and automated API testing. Import it into Postman to run the full suite of requests against a running instance.

---

## Deploy to Azure

Two GitHub Actions pipelines handle everything:

| Pipeline | File | Trigger | What it does |
|----------|------|---------|-------------|
| Infrastructure | `.github/workflows/infra.yml` | Manual | Terraform provisions AKS, ACR, MySQL, Key Vault (~15 min) |
| CI/CD | `.github/workflows/ci.yml` | Push to `main` | Build → Test → OWASP scan → Docker + Trivy → Push ACR → Deploy AKS |

### One-Time Setup

**1. Create Azure service principal:**

```bash
az login
SUB_ID=$(az account show --query id -o tsv)
az ad sp create-for-rbac --name "github-recipe-manager" --role Contributor --scopes /subscriptions/$SUB_ID --sdk-auth
```

**2. Add GitHub Secrets** (Settings → Secrets → Actions):

| Secret | Value |
|--------|-------|
| `AZURE_CREDENTIALS` | Full JSON from step 1 |
| `ARM_CLIENT_ID` | `clientId` from JSON |
| `ARM_CLIENT_SECRET` | `clientSecret` from JSON |
| `ARM_SUBSCRIPTION_ID` | `subscriptionId` from JSON |
| `ARM_TENANT_ID` | `tenantId` from JSON |

**3. Add `GH_PAT` secret** — a GitHub Personal Access Token with `repo` scope. This lets the infra pipeline auto-set Terraform output secrets for CI/CD.

**4. Run Infrastructure pipeline** → Actions → Infrastructure → Run workflow → `apply` / `prod`. Terraform outputs (`ACR_LOGIN_SERVER`, `AKS_CLUSTER_NAME`, `KEYVAULT_NAME`, etc.) are automatically saved as GitHub Secrets.

**5. Push to `main`** — CI/CD deploys automatically. External IP is printed in the workflow summary.

### Manual Deploy (alternative)

```bash
az login
./infra/deploy.sh               # full: Terraform + build + deploy
./infra/deploy.sh --skip-infra   # skip Terraform, just build + deploy
```

### Tear Down

Actions → Infrastructure → Run workflow → `destroy`

---

## API Reference

### Auth (public)

| Method | Endpoint | Body | Response |
|--------|----------|------|----------|
| POST | `/api/v1/auth/register` | `{"username":"...","password":"..."}` | JWT token |
| POST | `/api/v1/auth/login` | `{"username":"...","password":"..."}` | JWT token |

### Recipes (requires `Authorization: Bearer <token>`)

| Method | Endpoint | Description | Notes |
|--------|----------|-------------|-------|
| POST | `/api/v1/recipes` | Create recipe | You become owner |
| GET | `/api/v1/recipes/{id}` | Get by ID | Any authenticated user |
| GET | `/api/v1/recipes` | List/filter + pagination | See filters below |
| PUT | `/api/v1/recipes/{id}` | Update | Owner only (403 otherwise) |
| DELETE | `/api/v1/recipes/{id}` | Delete | Owner only (403 otherwise) |
| POST | `/api/v1/recipes/{id}/image` | Upload image | Multipart, owner only |

### Filter Parameters (GET `/api/v1/recipes`)

| Parameter | Type | Example |
|-----------|------|---------|
| `vegetarian` | Boolean | `?vegetarian=true` |
| `servings` | Integer | `?servings=4` |
| `includeIngredients` | List | `?includeIngredients=salmon,garlic` (AND) |
| `excludeIngredients` | List | `?excludeIngredients=butter` (NOT ANY) |
| `instructionSearch` | String | `?instructionSearch=oven` |
| `page`, `size`, `sort` | — | `?page=0&size=20&sort=name,asc` |

---

## Authentication

Register or login to get a JWT token. Pass it as `Authorization: Bearer <token>` on all recipe endpoints. Tokens expire in 24h. Only the recipe creator can update/delete their recipes; all authenticated users can read.

---

## Project Structure

```
src/main/java/my/recipe/
├── controller/          # RecipeController, AuthController
├── service/             # Business logic + ownership checks
├── repository/          # JPA repositories + Specification executor
├── model/               # Recipe, Ingredient, User entities
├── dto/                 # Request/Response DTOs
├── specification/       # Dynamic query filters (JPA Specifications)
├── mapper/              # MapStruct entity ↔ DTO mapping
├── security/            # JWT filter, SecurityConfig, token provider
├── exception/           # Global error handler, custom exceptions
└── config/              # OpenAPI, request logging

infra/                   # Terraform files (AKS, ACR, MySQL, Key Vault)
k8s/                     # Kubernetes manifests (deployment, HPA, ingress)
monitoring/              # Prometheus, Grafana dashboards, Loki, alerting rules
web-app/                 # Nginx-based web UI
postman/                 # API collection for Postman
docs/                    # SLOs and incident runbooks
```

## Further Improvements

- **Vulnerability Scans**
- **Domain name & SSL** — attach a custom domain with HTTPS via cert-manager and Let's Encrypt.
- **Caching** — add Redis caching for recipe listings to reduce database load.
- **Step-wise recipes with rich media** — replace plain-text instructions with ordered steps that support images, video, and GIFs.
- **Favourites, ratings & comments** — let users bookmark, rate, and comment on recipes.
- **Private recipes with sharing** — support private recipes with invite-based sharing to other users.
- **Nutritional information** — calculate calories and macros per serving from the ingredient list.
- **Social & messaging sharing** — enable one-click sharing of recipes to social media and messaging apps.
- **Ingredient quantity normalisation & scaling** — normalise units so ingredient amounts scale automatically with serving size.