# ─────────────────────────────────────────────────────────────
# Azure Database for MySQL — Flexible Server
# ─────────────────────────────────────────────────────────────

resource "azurerm_mysql_flexible_server" "main" {
  count                  = var.deploy_mysql ? 1 : 0
  name                   = "mysql-recipe-mgr-${random_string.suffix.result}"
  resource_group_name    = azurerm_resource_group.main.name
  location               = azurerm_resource_group.main.location
  administrator_login    = var.mysql_admin_username
  administrator_password = random_password.mysql_password.result
  sku_name               = var.mysql_sku
  version                = var.mysql_version

  storage {
    size_gb           = var.mysql_storage_gb
    auto_grow_enabled = true
  }

  backup_retention_days        = 7
  geo_redundant_backup_enabled = false

  tags = merge(var.tags, {
    environment = var.environment
    project     = "recipe-manager"
  })

  lifecycle {
    prevent_destroy = false # Set true for production
    ignore_changes  = [zone]
  }
}

# ── Application database ─────────────────────────────────────
resource "azurerm_mysql_flexible_database" "app" {
  count               = var.deploy_mysql ? 1 : 0
  name                = var.mysql_database_name
  resource_group_name = azurerm_resource_group.main.name
  server_name         = azurerm_mysql_flexible_server.main[0].name
  charset             = "utf8mb4"
  collation           = "utf8mb4_unicode_ci"
}

# ── Firewall: Allow Azure services ───────────────────────────
# Start=0.0.0.0, End=0.0.0.0 is the Azure-convention for
# "allow all Azure-internal traffic" (AKS, Functions, etc.)
resource "azurerm_mysql_flexible_server_firewall_rule" "allow_azure" {
  count               = var.deploy_mysql ? 1 : 0
  name                = "AllowAzureServices"
  resource_group_name = azurerm_resource_group.main.name
  server_name         = azurerm_mysql_flexible_server.main[0].name
  start_ip_address    = "0.0.0.0"
  end_ip_address      = "0.0.0.0"
}

# ── (Optional) Allow your dev machine IP ─────────────────────
# Uncomment and set your public IP for local development against
# the Azure MySQL instance.
#
# resource "azurerm_mysql_flexible_server_firewall_rule" "allow_dev" {
#   name                = "AllowDevMachine"
#   resource_group_name = azurerm_resource_group.main.name
#   server_name         = azurerm_mysql_flexible_server.main.name
#   start_ip_address    = "YOUR_PUBLIC_IP"
#   end_ip_address      = "YOUR_PUBLIC_IP"
# }

# ── Server parameters ────────────────────────────────────────
resource "azurerm_mysql_flexible_server_configuration" "require_ssl" {
  count               = var.deploy_mysql ? 1 : 0
  name                = "require_secure_transport"
  resource_group_name = azurerm_resource_group.main.name
  server_name         = azurerm_mysql_flexible_server.main[0].name
  value               = "ON"
}

resource "azurerm_mysql_flexible_server_configuration" "slow_query_log" {
  count               = var.deploy_mysql ? 1 : 0
  name                = "slow_query_log"
  resource_group_name = azurerm_resource_group.main.name
  server_name         = azurerm_mysql_flexible_server.main[0].name
  value               = "ON"
}
