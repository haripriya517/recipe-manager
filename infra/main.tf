# ─────────────────────────────────────────────────────────────
# Recipe Manager — Azure Infrastructure (Terraform)
# ─────────────────────────────────────────────────────────────
# Provisions: Resource Group, AKS, ACR, MySQL Flexible Server,
#             Key Vault with CSI-driver secret sync
# ─────────────────────────────────────────────────────────────

terraform {
  required_version = ">= 1.5.0"

  required_providers {
    azurerm = {
      source  = "hashicorp/azurerm"
      version = "~> 3.116"
    }
    azuread = {
      source  = "hashicorp/azuread"
      version = "~> 2.47"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.6"
    }
  }

  # ── Remote backend (uncomment after running bootstrap-backend.sh) ──
  # backend "azurerm" {
  #   resource_group_name  = "rg-recipe-manager-tfstate"
  #   storage_account_name = "strecipemgrtfstate"
  #   container_name       = "tfstate"
  #   key                  = "recipe-manager.tfstate"
  # }
}

provider "azurerm" {
  features {
    key_vault {
      purge_soft_delete_on_destroy    = false
      recover_soft_deleted_key_vaults = true
    }
    resource_group {
      prevent_deletion_if_contains_resources = false
    }
  }
}

provider "azuread" {}

# ── Data sources ──────────────────────────────────────────────
data "azurerm_client_config" "current" {}

# ── Random suffixes for globally-unique names ─────────────────
resource "random_string" "suffix" {
  length  = 6
  lower   = true
  upper   = false
  numeric = true
  special = false
}

resource "random_password" "mysql_password" {
  length           = 24
  special          = true
  override_special = "!@#$%^&*"
  min_lower        = 4
  min_upper        = 4
  min_numeric      = 4
  min_special      = 2
}

resource "random_password" "jwt_secret" {
  length           = 64
  special          = true
  override_special = "!@#$%^&*"
  min_lower        = 8
  min_upper        = 8
  min_numeric      = 8
  min_special      = 4
}

resource "random_password" "grafana_password" {
  length           = 24
  special          = true
  override_special = "!@#"
  min_lower        = 4
  min_upper        = 4
  min_numeric      = 4
  min_special      = 2
}
