# ─────────────────────────────────────────────────────────────
# Azure Kubernetes Service (AKS) — Free Tier
# ─────────────────────────────────────────────────────────────
# Free-tier details:
#   • Control plane : Free (no SLA)
#   • Node VM       : Standard_D4als_v7 (AMD EPYC, 4 vCPUs, 8 GiB RAM)
#   • Node count    : 1 (fixed; no autoscaling to minimise cost)
# ─────────────────────────────────────────────────────────────

resource "azurerm_kubernetes_cluster" "main" {
  name                = "aks-recipe-manager"
  resource_group_name = azurerm_resource_group.main.name
  location            = azurerm_resource_group.main.location
  dns_prefix          = "recipe-manager"
  kubernetes_version  = var.kubernetes_version
  sku_tier            = "Free"               # Free control plane (no SLA)

  # ── Default node pool (single node, no autoscaling) ─────────
  default_node_pool {
    name                        = "default"
    vm_size                     = var.aks_vm_size       # Standard_D2als_v7 (smallest available)
    temporary_name_for_rotation = "tmpdefault"
    enable_auto_scaling         = false                 # Disabled to control cost
    node_count          = var.aks_node_count    # Fixed at 1 for free tier
    os_disk_size_gb     = 30
    os_disk_type        = "Managed"
    type                = "VirtualMachineScaleSets"

    node_labels = {
      "environment" = var.environment
      "app"         = "recipe-manager"
    }
  }

  # ── System-assigned managed identity ────────────────────────
  identity {
    type = "SystemAssigned"
  }

  # ── Network profile ────────────────────────────────────────
  network_profile {
    network_plugin    = "azure"
    load_balancer_sku = "standard"
    service_cidr      = "10.0.0.0/16"
    dns_service_ip    = "10.0.0.10"
  }

  # ── Key Vault CSI driver (auto-installs the SecretStore CSI) ─
  key_vault_secrets_provider {
    secret_rotation_enabled = true
  }

  # ── Azure Monitor (container insights) ──────────────────────
  oms_agent {
    log_analytics_workspace_id = azurerm_log_analytics_workspace.main.id
  }

  tags = merge(var.tags, {
    environment = var.environment
    project     = "recipe-manager"
  })
}

# ── Log Analytics workspace for Container Insights ────────────
resource "azurerm_log_analytics_workspace" "main" {
  name                = "law-recipe-manager-${random_string.suffix.result}"
  resource_group_name = azurerm_resource_group.main.name
  location            = azurerm_resource_group.main.location
  sku                 = "PerGB2018"
  retention_in_days   = 30

  tags = merge(var.tags, {
    environment = var.environment
    project     = "recipe-manager"
  })

  lifecycle {
    # Prevent spurious "provider inconsistent result" errors on tag-only diffs
    ignore_changes = [tags]
  }
}
