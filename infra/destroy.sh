#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────
# destroy.sh — Tear down all Recipe Manager Azure resources
# ─────────────────────────────────────────────────────────────
# This script cleanly removes:
#   1. Kubernetes workloads (deployments, services, configmaps, etc.)
#   2. Helm releases (NGINX Ingress Controller)
#   3. Azure infrastructure via Terraform destroy
#
# Prerequisites:
#   1. Azure CLI installed and logged in (az login)
#   2. Terraform >= 1.5 installed
#   3. kubectl installed
#   4. Helm installed
#
# Usage:
#   ./infra/destroy.sh                # Full teardown with confirmation
#   ./infra/destroy.sh --auto-approve # Skip confirmation prompts
#   ./infra/destroy.sh --k8s-only     # Only remove K8s workloads, keep infra
# ─────────────────────────────────────────────────────────────
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
INFRA_DIR="$SCRIPT_DIR"
K8S_DIR="$PROJECT_ROOT/k8s"

AUTO_APPROVE=false
K8S_ONLY=false

for arg in "$@"; do
  case "$arg" in
    --auto-approve) AUTO_APPROVE=true ;;
    --k8s-only)     K8S_ONLY=true ;;
    *)
      echo "Unknown option: $arg"
      echo "Usage: $0 [--auto-approve] [--k8s-only]"
      exit 1
      ;;
  esac
done

echo "╔═══════════════════════════════════════════════════════╗"
echo "║   Recipe Manager — Infrastructure DESTROY             ║"
echo "╚═══════════════════════════════════════════════════════╝"
echo ""
echo "⚠️  This will PERMANENTLY DELETE all Azure resources!"
echo ""

# ── Pre-flight checks ────────────────────────────────────────
for cmd in az terraform kubectl helm; do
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

# ── Read Terraform outputs (best-effort) ──────────────────────
cd "$INFRA_DIR"
echo "📖 Reading Terraform outputs..."

AKS_CLUSTER=$(terraform output -raw aks_cluster_name 2>/dev/null || echo "")
RESOURCE_GROUP=$(terraform output -raw resource_group_name 2>/dev/null || echo "")
ACR_LOGIN_SERVER=$(terraform output -raw acr_login_server 2>/dev/null || echo "")
KEYVAULT_NAME=$(terraform output -raw keyvault_name 2>/dev/null || echo "")
MYSQL_FQDN=$(terraform output -raw mysql_fqdn 2>/dev/null || echo "not-deployed")

if [ -n "$AKS_CLUSTER" ] && [ -n "$RESOURCE_GROUP" ]; then
  echo "  AKS:       $AKS_CLUSTER"
  echo "  RG:        $RESOURCE_GROUP"
  echo "  ACR:       ${ACR_LOGIN_SERVER:-N/A}"
  echo "  Key Vault: ${KEYVAULT_NAME:-N/A}"
  echo "  MySQL:     ${MYSQL_FQDN:-N/A}"
else
  echo "  ⚠️  Could not read Terraform outputs (state may not exist)."
  echo "  Will still attempt terraform destroy."
fi
echo ""

# ── Confirmation ──────────────────────────────────────────────
if [ "$AUTO_APPROVE" = false ]; then
  echo "This will destroy:"
  echo "  • All Kubernetes deployments, services, configmaps"
  echo "  • NGINX Ingress Controller (Helm release)"
  echo "  • AKS cluster, ACR, Key Vault, MySQL, App Insights"
  echo "  • Log Analytics workspace, Monitor alerts"
  echo "  • Resource Group: ${RESOURCE_GROUP:-rg-recipe-manager}"
  echo ""
  read -rp "Type 'destroy' to confirm: " CONFIRM
  if [[ "$CONFIRM" != "destroy" ]]; then
    echo "Aborted."
    exit 0
  fi
  echo ""
fi

# ══════════════════════════════════════════════════════════════
# STEP 1: Remove Kubernetes workloads
# ══════════════════════════════════════════════════════════════
echo "═══ Step 1/3: Removing Kubernetes workloads ═══"

# Try to connect to AKS (may fail if cluster is already gone)
KUBECTL_OK=false
if [ -n "$AKS_CLUSTER" ] && [ -n "$RESOURCE_GROUP" ]; then
  if az aks get-credentials \
       --resource-group "$RESOURCE_GROUP" \
       --name "$AKS_CLUSTER" \
       --overwrite-existing 2>/dev/null; then
    KUBECTL_OK=true
  fi
fi

if [ "$KUBECTL_OK" = true ]; then
  echo "  Deleting application deployments..."
  kubectl delete deployment recipe-manager --ignore-not-found 2>/dev/null || true
  kubectl delete deployment recipe-web --ignore-not-found 2>/dev/null || true

  echo "  Deleting services..."
  kubectl delete service recipe-manager-service --ignore-not-found 2>/dev/null || true
  kubectl delete service recipe-web-service --ignore-not-found 2>/dev/null || true

  echo "  Deleting ingress..."
  kubectl delete ingress recipe-manager-ingress --ignore-not-found 2>/dev/null || true

  echo "  Deleting ConfigMaps..."
  kubectl delete configmap recipe-manager-config --ignore-not-found 2>/dev/null || true
  kubectl delete configmap recipe-web-nginx-config --ignore-not-found 2>/dev/null || true
  kubectl delete configmap prometheus-config --ignore-not-found 2>/dev/null || true
  kubectl delete configmap prometheus-alerting-rules --ignore-not-found 2>/dev/null || true
  kubectl delete configmap grafana-config --ignore-not-found 2>/dev/null || true
  kubectl delete configmap grafana-dashboards --ignore-not-found 2>/dev/null || true

  echo "  Deleting SecretProviderClass and secrets..."
  kubectl delete secretproviderclass recipe-manager-secrets --ignore-not-found 2>/dev/null || true
  kubectl delete secret recipe-manager-secret --ignore-not-found 2>/dev/null || true
  kubectl delete secret acr-secret --ignore-not-found 2>/dev/null || true

  echo "  Deleting HPA..."
  kubectl delete hpa recipe-manager-hpa --ignore-not-found 2>/dev/null || true

  echo "  Waiting for pods to terminate..."
  kubectl wait --for=delete pod -l app=recipe-manager --timeout=60s 2>/dev/null || true
  kubectl wait --for=delete pod -l app=recipe-web --timeout=60s 2>/dev/null || true

  # ── Remove NGINX Ingress Controller (Helm) ──────────────────
  echo "  Removing NGINX Ingress Controller..."
  helm uninstall ingress-nginx --namespace ingress-nginx --wait --timeout 120s 2>/dev/null || true
  kubectl delete namespace ingress-nginx --ignore-not-found 2>/dev/null || true

  echo "  ✅ Kubernetes workloads removed"
else
  echo "  ⚠️  Could not connect to AKS — skipping K8s cleanup"
  echo "  (Cluster may already be deleted or credentials expired)"
fi
echo ""

if [ "$K8S_ONLY" = true ]; then
  echo "╔═══════════════════════════════════════════════════════╗"
  echo "║  ✅  K8s workloads removed (--k8s-only mode)         ║"
  echo "║  Azure infrastructure was NOT destroyed.             ║"
  echo "╚═══════════════════════════════════════════════════════╝"
  exit 0
fi

# ══════════════════════════════════════════════════════════════
# STEP 2: Terraform destroy
# ══════════════════════════════════════════════════════════════
echo "═══ Step 2/3: Terraform destroy — removing Azure resources ═══"
cd "$INFRA_DIR"

# Ensure Terraform is initialised
terraform init -upgrade -input=false 2>/dev/null || true

if [ "$AUTO_APPROVE" = true ]; then
  terraform destroy -auto-approve
else
  terraform destroy
fi
echo ""

# ══════════════════════════════════════════════════════════════
# STEP 3: Clean up local state (optional)
# ══════════════════════════════════════════════════════════════
echo "═══ Step 3/3: Cleaning up local files ═══"

# Remove Terraform local state files (only if using local backend)
if [ -f "$INFRA_DIR/terraform.tfstate" ]; then
  echo "  Removing terraform.tfstate..."
  rm -f "$INFRA_DIR/terraform.tfstate"
  rm -f "$INFRA_DIR/terraform.tfstate.backup"
fi

# Remove .terraform lock file (keeps .terraform directory for re-init)
rm -f "$INFRA_DIR/.terraform.lock.hcl" 2>/dev/null || true

# Remove kubectl context for the deleted cluster
if [ -n "$AKS_CLUSTER" ]; then
  echo "  Removing kubectl context for $AKS_CLUSTER..."
  kubectl config delete-context "$AKS_CLUSTER" 2>/dev/null || true
  kubectl config delete-cluster "$AKS_CLUSTER" 2>/dev/null || true
  kubectl config unset "users.clusterUser_${RESOURCE_GROUP}_${AKS_CLUSTER}" 2>/dev/null || true
fi

echo ""
echo "╔═══════════════════════════════════════════════════════╗"
echo "║   ✅  Infrastructure Destroyed                        ║"
echo "╠═══════════════════════════════════════════════════════╣"
echo "║  All Azure resources have been removed.               ║"
echo "║                                                       ║"
echo "║  Note: If you used a remote Terraform backend, the    ║"
echo "║  state storage account (rg-recipe-manager-tfstate)    ║"
echo "║  was NOT deleted. Remove it manually if needed:       ║"
echo "║                                                       ║"
echo "║  az group delete --name rg-recipe-manager-tfstate     ║"
echo "╚═══════════════════════════════════════════════════════╝"
