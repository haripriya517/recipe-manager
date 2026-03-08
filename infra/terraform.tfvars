# ─────────────────────────────────────────────────────────────
# Default variable values for Recipe Manager Azure deployment
# ─────────────────────────────────────────────────────────────

resource_group_name = "rg-recipe-manager"
location            = "westeurope"   # eastus2 / uksouth lack MySQL Flexible Server support in free subscriptions
environment         = "prod"

# AKS (Free Tier: control plane free, Standard_D4als_v7 node — 4 vCPUs, 8 GiB RAM)
aks_vm_size    = "Standard_D4als_v7"
aks_node_count = 1
kubernetes_version = "1.32"

# MySQL
deploy_mysql         = true
mysql_admin_username = "recipe_admin"
mysql_sku            = "B_Standard_B1ms"
mysql_storage_gb     = 32
mysql_version        = "8.0.21"
mysql_database_name  = "recipe_manager"

# ACR
acr_sku = "Basic"

# Monitoring
alert_notification_email = "ops@example.com"
appinsights_daily_cap_gb = 1

# Tags
tags = {
  team        = "backend"
  cost_center = "engineering"
}
