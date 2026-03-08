# ─────────────────────────────────────────────────────────────
# Azure Container Registry (ACR)
# ─────────────────────────────────────────────────────────────

resource "azurerm_container_registry" "main" {
  name                = "acrrecipemgr${random_string.suffix.result}"
  resource_group_name = azurerm_resource_group.main.name
  location            = azurerm_resource_group.main.location
  sku                 = var.acr_sku
  admin_enabled       = true # Needed for initial setup; disable after AAD integration

  tags = merge(var.tags, {
    environment = var.environment
    project     = "recipe-manager"
  })
}

# NOTE: AKS will pull from ACR using admin credentials (admin_enabled=true).
# Role assignment is commented out due to permission constraints on Free tier.
# Uncomment and run manually if Standard/Premium tier access allows.
# resource "azurerm_role_assignment" "aks_acr_pull" {
#   principal_id                     = azurerm_kubernetes_cluster.main.kubelet_identity[0].object_id
#   role_definition_name             = "AcrPull"
#   scope                            = azurerm_container_registry.main.id
#   skip_service_principal_aad_check = true
# }
