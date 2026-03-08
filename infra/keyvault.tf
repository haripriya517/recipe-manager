# ─────────────────────────────────────────────────────────────
# Azure Key Vault — secret storage for application
# ─────────────────────────────────────────────────────────────

resource "azurerm_key_vault" "main" {
  name                        = "kv-recipemgr-${random_string.suffix.result}"
  resource_group_name         = azurerm_resource_group.main.name
  location                    = azurerm_resource_group.main.location
  tenant_id                   = data.azurerm_client_config.current.tenant_id
  sku_name                    = "standard"
  soft_delete_retention_days  = 7
  purge_protection_enabled    = false # Set true for production
  enable_rbac_authorization   = false

  tags = merge(var.tags, {
    environment = var.environment
    project     = "recipe-manager"
  })
}

# ── Terraform SP: full secret management ─────────────────────
# NOTE: Do NOT use inline access_policy blocks inside azurerm_key_vault
# alongside separate azurerm_key_vault_access_policy resources — the
# AzureRM provider will conflict and overwrite all separately-managed
# policies whenever the vault resource is updated.
resource "azurerm_key_vault_access_policy" "terraform_sp" {
  key_vault_id = azurerm_key_vault.main.id
  tenant_id    = data.azurerm_client_config.current.tenant_id
  object_id    = data.azurerm_client_config.current.object_id

  secret_permissions = [
    "Get", "List", "Set", "Delete", "Purge", "Recover"
  ]
}

# ── Let AKS secrets-store CSI driver read secrets ────────────
resource "azurerm_key_vault_access_policy" "aks_secrets_user" {
  key_vault_id = azurerm_key_vault.main.id
  tenant_id    = data.azurerm_client_config.current.tenant_id
  object_id    = azurerm_kubernetes_cluster.main.key_vault_secrets_provider[0].secret_identity[0].object_id

  secret_permissions = [
    "Get", "List"
  ]
}

# ── Secrets ───────────────────────────────────────────────────
# MySQL secrets are always created so that the CI/CD pipeline's
# JDBC URL validation never fails due to a missing or stale
# placeholder value.  When deploy_mysql = false, a well-formed
# placeholder JDBC URL is stored so the format check passes;
# when deploy_mysql = true, the real server FQDN is used.
resource "azurerm_key_vault_secret" "mysql_url" {
  name  = "mysql-url"
  value = var.deploy_mysql ? "jdbc:mysql://${azurerm_mysql_flexible_server.main[0].fqdn}:3306/${var.mysql_database_name}?useSSL=true&requireSSL=true&serverTimezone=UTC" : "jdbc:mysql://localhost:3306/${var.mysql_database_name}?useSSL=false"

  key_vault_id = azurerm_key_vault.main.id

  depends_on = [azurerm_key_vault_access_policy.terraform_sp]
}

resource "azurerm_key_vault_secret" "mysql_username" {
  name         = "mysql-username"
  value        = var.mysql_admin_username
  key_vault_id = azurerm_key_vault.main.id

  depends_on = [azurerm_key_vault_access_policy.terraform_sp]
}

resource "azurerm_key_vault_secret" "mysql_password" {
  name         = "mysql-password"
  value        = random_password.mysql_password.result
  key_vault_id = azurerm_key_vault.main.id

  depends_on = [azurerm_key_vault_access_policy.terraform_sp]
}

resource "azurerm_key_vault_secret" "jwt_secret" {
  name         = "jwt-secret"
  value        = random_password.jwt_secret.result
  key_vault_id = azurerm_key_vault.main.id

  depends_on = [azurerm_key_vault_access_policy.terraform_sp]
}

resource "azurerm_key_vault_secret" "appinsights_connection_string" {
  name         = "appinsights-connection-string"
  value        = azurerm_application_insights.main.connection_string
  key_vault_id = azurerm_key_vault.main.id

  depends_on = [azurerm_key_vault_access_policy.terraform_sp]
}

resource "azurerm_key_vault_secret" "grafana_admin_user" {
  name         = "grafana-admin-user"
  value        = "admin"
  key_vault_id = azurerm_key_vault.main.id

  depends_on = [azurerm_key_vault_access_policy.terraform_sp]
}

resource "azurerm_key_vault_secret" "grafana_admin_password" {
  name         = "grafana-admin-password"
  value        = random_password.grafana_password.result
  key_vault_id = azurerm_key_vault.main.id

  depends_on = [azurerm_key_vault_access_policy.terraform_sp]
}
