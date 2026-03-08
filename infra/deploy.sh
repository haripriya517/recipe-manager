#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────
# deploy.sh — End-to-end deployment of Recipe Manager to Azure
# ─────────────────────────────────────────────────────────────
# Prerequisites:
#   1. Azure CLI installed and logged in (az login)
#   2. Terraform >= 1.5 installed
#   3. Docker installed
#   4. kubectl installed
#   5. Helm installed
#
# Usage:
#   ./infra/deploy.sh              # Full deployment
#   ./infra/deploy.sh --skip-infra # Skip Terraform, only build & deploy
# ─────────────────────────────────────────────────────────────
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
INFRA_DIR="$SCRIPT_DIR"
K8S_DIR="$PROJECT_ROOT/k8s"

SKIP_INFRA=false
if [[ "${1:-}" == "--skip-infra" ]]; then
  SKIP_INFRA=true
fi

echo "╔═══════════════════════════════════════════════════════╗"
echo "║   Recipe Manager — Azure Deployment                   ║"
echo "╚═══════════════════════════════════════════════════════╝"

# ── Pre-flight checks ────────────────────────────────────────
for cmd in az terraform docker kubectl helm; do
  if ! command -v "$cmd" &>/dev/null; then
    echo "❌ $cmd is not installed. Please install it first."
    exit 1
  fi
done

if ! az account show &>/dev/null; then
  echo "❌ Not logged in to Azure. Run: az login"
  exit 1
fi

echo "✅ All prerequisites met"
echo ""

# ══════════════════════════════════════════════════════════════
# STEP 1: Provision Azure infrastructure with Terraform
# ══════════════════════════════════════════════════════════════
if [ "$SKIP_INFRA" = false ]; then
  echo "═══ Step 1/6: Terraform — provisioning Azure resources ═══"
  cd "$INFRA_DIR"
  terraform init -upgrade
  terraform plan -out=tfplan
  echo ""
  read -rp "Apply this plan? (yes/no): " CONFIRM
  if [[ "$CONFIRM" != "yes" ]]; then
    echo "Aborted."
    exit 0
  fi
  terraform apply tfplan
  rm -f tfplan
  echo ""
fi

# ── Read Terraform outputs ────────────────────────────────────
cd "$INFRA_DIR"
echo "📖 Reading Terraform outputs..."

ACR_LOGIN_SERVER=$(terraform output -raw acr_login_server)
ACR_NAME=$(terraform output -raw acr_name)
AKS_CLUSTER=$(terraform output -raw aks_cluster_name)
RESOURCE_GROUP=$(terraform output -raw resource_group_name)
KEYVAULT_NAME=$(terraform output -raw keyvault_name)
TENANT_ID=$(terraform output -raw tenant_id)
KUBELET_IDENTITY=$(terraform output -raw aks_secrets_provider_identity_client_id)
MYSQL_FQDN=$(terraform output -raw mysql_fqdn)
APPINSIGHTS_NAME=$(terraform output -raw application_insights_name 2>/dev/null || echo 'N/A')
LOG_ANALYTICS_WS=$(terraform output -raw log_analytics_workspace_name 2>/dev/null || echo 'N/A')

echo "  ACR:           $ACR_LOGIN_SERVER"
echo "  AKS:           $AKS_CLUSTER"
echo "  Key Vault:     $KEYVAULT_NAME"
echo "  MySQL:         $MYSQL_FQDN"
echo "  App Insights:  $APPINSIGHTS_NAME"
echo "  Log Analytics: $LOG_ANALYTICS_WS"
echo ""

# ══════════════════════════════════════════════════════════════
# STEP 2: Connect kubectl to AKS
# ══════════════════════════════════════════════════════════════
echo "═══ Step 2/6: Connecting kubectl to AKS ═══"
az aks get-credentials \
  --resource-group "$RESOURCE_GROUP" \
  --name "$AKS_CLUSTER" \
  --overwrite-existing

echo "  Nodes:"
kubectl get nodes -o wide
echo ""

# ══════════════════════════════════════════════════════════════
# STEP 3: Build and push Docker image to ACR
# ══════════════════════════════════════════════════════════════
echo "═══ Step 3/6: Building & pushing Docker image to ACR ═══"
az acr login --name "$ACR_NAME"

IMAGE_TAG="$(git -C "$PROJECT_ROOT" rev-parse --short HEAD 2>/dev/null || echo 'latest')"
FULL_IMAGE="$ACR_LOGIN_SERVER/recipe-manager:$IMAGE_TAG"

echo "  Building backend: $FULL_IMAGE"
docker build -t "$FULL_IMAGE" -t "$ACR_LOGIN_SERVER/recipe-manager:latest" "$PROJECT_ROOT"

WEB_IMAGE="$ACR_LOGIN_SERVER/recipe-web:$IMAGE_TAG"
echo "  Building web UI: $WEB_IMAGE"
docker build -t "$WEB_IMAGE" -t "$ACR_LOGIN_SERVER/recipe-web:latest" "$PROJECT_ROOT/web-app"

echo "  Pushing to ACR..."
docker push "$FULL_IMAGE"
docker push "$ACR_LOGIN_SERVER/recipe-manager:latest"
docker push "$WEB_IMAGE"
docker push "$ACR_LOGIN_SERVER/recipe-web:latest"
echo ""

# ══════════════════════════════════════════════════════════════
# STEP 4: Install NGINX Ingress Controller via Helm
# ══════════════════════════════════════════════════════════════
echo "═══ Step 4/6: Installing NGINX Ingress Controller ═══"
helm repo add ingress-nginx https://kubernetes.github.io/ingress-nginx 2>/dev/null || true
helm repo update

if helm status ingress-nginx -n ingress-nginx &>/dev/null; then
  echo "  NGINX Ingress already installed — upgrading"
  helm upgrade ingress-nginx ingress-nginx/ingress-nginx \
    --namespace ingress-nginx \
    --set controller.replicaCount=2 \
    --set controller.service.externalTrafficPolicy=Local
else
  echo "  Installing NGINX Ingress Controller..."
  kubectl create namespace ingress-nginx 2>/dev/null || true
  helm install ingress-nginx ingress-nginx/ingress-nginx \
    --namespace ingress-nginx \
    --set controller.replicaCount=2 \
    --set controller.service.externalTrafficPolicy=Local
fi
echo ""

# ══════════════════════════════════════════════════════════════
# STEP 5: Apply Kubernetes manifests
# ══════════════════════════════════════════════════════════════
echo "═══ Step 5/6: Deploying to Kubernetes ═══"

# Substitute placeholders in SecretProviderClass
echo "  Templating secret-provider-class.yaml..."
sed -e "s|\${KUBELET_IDENTITY_CLIENT_ID}|${KUBELET_IDENTITY}|g" \
    -e "s|\${KEYVAULT_NAME}|${KEYVAULT_NAME}|g" \
    -e "s|\${TENANT_ID}|${TENANT_ID}|g" \
    "$K8S_DIR/secret-provider-class.yaml" | kubectl apply -f -

# Substitute ACR login server in deployment
echo "  Templating deployment.yaml..."
sed -e "s|\${ACR_LOGIN_SERVER}|${ACR_LOGIN_SERVER}|g" \
    "$K8S_DIR/deployment.yaml" | kubectl apply -f -

# Apply remaining backend manifests
kubectl apply -f "$K8S_DIR/configmap.yaml"
kubectl apply -f "$K8S_DIR/service.yaml"
kubectl apply -f "$K8S_DIR/hpa.yaml"

# Deploy Prometheus + Grafana + Loki + Promtail sidecar configs
echo "  Deploying monitoring sidecar configs..."
kubectl apply -f "$K8S_DIR/prometheus-configmap.yaml"
kubectl apply -f "$K8S_DIR/prometheus-alerting-rules-configmap.yaml"
kubectl apply -f "$K8S_DIR/grafana-configmap.yaml"
kubectl apply -f "$K8S_DIR/loki-configmap.yaml"
kubectl apply -f "$K8S_DIR/promtail-configmap.yaml"

# Create Grafana dashboards ConfigMap from JSON files
echo "  Creating Grafana dashboards ConfigMap..."
kubectl create configmap grafana-dashboards \
  --from-file="$PROJECT_ROOT/monitoring/dashboards/" \
  --dry-run=client -o yaml | kubectl apply -f -

# Deploy Web UI
echo "  Deploying Web UI..."
kubectl apply -f "$K8S_DIR/web-configmap.yaml"
sed -e "s|\${ACR_LOGIN_SERVER}|${ACR_LOGIN_SERVER}|g" \
    "$K8S_DIR/web-deployment.yaml" | kubectl apply -f -
kubectl apply -f "$K8S_DIR/web-service.yaml"

# Apply ingress (routes to web UI)
kubectl apply -f "$K8S_DIR/ingress.yaml"

# Set the exact image tags
kubectl set image deployment/recipe-manager \
  "recipe-manager=$FULL_IMAGE"
kubectl set image deployment/recipe-web \
  "recipe-web=$WEB_IMAGE"

echo ""
echo "  Waiting for rollouts..."
kubectl rollout status deployment/recipe-manager --timeout=300s
kubectl rollout status deployment/recipe-web --timeout=120s
echo ""

# ══════════════════════════════════════════════════════════════
# STEP 6: Print the application URL
# ══════════════════════════════════════════════════════════════
echo "═══ Step 6/6: Getting application URL ═══"
echo "  Waiting for external IP (may take 1-2 minutes)..."
for i in $(seq 1 30); do
  EXTERNAL_IP=$(kubectl get svc -n ingress-nginx ingress-nginx-controller \
    -o jsonpath='{.status.loadBalancer.ingress[0].ip}' 2>/dev/null || true)
  if [ -n "$EXTERNAL_IP" ]; then
    break
  fi
  sleep 10
done

echo ""
echo "╔═══════════════════════════════════════════════════════╗"
echo "║   ✅  Deployment Complete!                            ║"
echo "╠═══════════════════════════════════════════════════════╣"
if [ -n "${EXTERNAL_IP:-}" ]; then
echo "║  Web UI:       http://$EXTERNAL_IP                     "
echo "║  API:          http://$EXTERNAL_IP/api/v1/             "
echo "║  Swagger UI:   http://$EXTERNAL_IP/swagger-ui/         "
echo "║  Grafana:      http://$EXTERNAL_IP/grafana/            "
echo "║  Health:       http://$EXTERNAL_IP/actuator/health     "
else
echo "║  External IP not yet assigned. Check with:            ║"
echo "║  kubectl get svc -n ingress-nginx                     ║"
fi
echo "║                                                       ║"
echo "║  Azure Resources:                                     ║"
echo "║  AKS:            $AKS_CLUSTER"
echo "║  ACR:            $ACR_LOGIN_SERVER"
echo "║  MySQL:          $MYSQL_FQDN"
echo "║  Key Vault:      $KEYVAULT_NAME"
echo "║  App Insights:   $APPINSIGHTS_NAME"
echo "║  Log Analytics:  $LOG_ANALYTICS_WS"
echo "╚═══════════════════════════════════════════════════════╝"
