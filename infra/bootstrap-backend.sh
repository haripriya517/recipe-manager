#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────
# Bootstrap remote Terraform state backend in Azure
# Run this ONCE before the first `terraform apply`.
# ─────────────────────────────────────────────────────────────
set -euo pipefail

RESOURCE_GROUP="rg-recipe-manager-tfstate"
LOCATION="westeurope"
STORAGE_ACCOUNT="strecipemgrtfstate"
CONTAINER="tfstate"

echo "╔═══════════════════════════════════════════════════════╗"
echo "║  Bootstrap — Terraform Remote State Backend           ║"
echo "╚═══════════════════════════════════════════════════════╝"

# Check Azure CLI login
if ! az account show &>/dev/null; then
  echo "❌ Not logged in to Azure. Run: az login"
  exit 1
fi

echo "📦 Creating resource group: $RESOURCE_GROUP"
az group create \
  --name "$RESOURCE_GROUP" \
  --location "$LOCATION" \
  --output none

echo "📦 Creating storage account: $STORAGE_ACCOUNT"
az storage account create \
  --name "$STORAGE_ACCOUNT" \
  --resource-group "$RESOURCE_GROUP" \
  --location "$LOCATION" \
  --sku Standard_LRS \
  --kind StorageV2 \
  --min-tls-version TLS1_2 \
  --output none

echo "📦 Creating blob container: $CONTAINER"
az storage container create \
  --name "$CONTAINER" \
  --account-name "$STORAGE_ACCOUNT" \
  --auth-mode login \
  --output none

echo ""
echo "✅ Backend ready! Uncomment the backend block in infra/main.tf:"
echo ""
echo '  backend "azurerm" {'
echo "    resource_group_name  = \"$RESOURCE_GROUP\""
echo "    storage_account_name = \"$STORAGE_ACCOUNT\""
echo "    container_name       = \"$CONTAINER\""
echo '    key                  = "recipe-manager.tfstate"'
echo "  }"
echo ""
echo "Then run: cd infra && terraform init"
