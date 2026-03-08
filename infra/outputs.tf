# ─────────────────────────────────────────────────────────────
# Outputs — values needed after terraform apply
# ─────────────────────────────────────────────────────────────

# ── Resource Group ────────────────────────────────────────────
output "resource_group_name" {
  description = "Name of the resource group"
  value       = azurerm_resource_group.main.name
}

# ── AKS ───────────────────────────────────────────────────────
output "aks_cluster_name" {
  description = "Name of the AKS cluster"
  value       = azurerm_kubernetes_cluster.main.name
}

output "aks_kube_config" {
  description = "Kubeconfig for the AKS cluster (sensitive)"
  value       = azurerm_kubernetes_cluster.main.kube_config_raw
  sensitive   = true
}

output "aks_secrets_provider_identity_client_id" {
  description = "Client ID of the AKS Key Vault Secrets Provider addon identity (for SecretProviderClass)"
  value       = azurerm_kubernetes_cluster.main.key_vault_secrets_provider[0].secret_identity[0].client_id
}

# ── ACR ───────────────────────────────────────────────────────
output "acr_login_server" {
  description = "ACR login server URL (e.g., acrrecipemgrxyz.azurecr.io)"
  value       = azurerm_container_registry.main.login_server
}

output "acr_name" {
  description = "Name of the ACR"
  value       = azurerm_container_registry.main.name
}

# ── MySQL ─────────────────────────────────────────────────────
output "mysql_fqdn" {
  description = "Fully qualified domain name of the MySQL server"
  value       = var.deploy_mysql ? azurerm_mysql_flexible_server.main[0].fqdn : "not-deployed"
}

output "mysql_database_name" {
  description = "Name of the application database"
  value       = var.deploy_mysql ? azurerm_mysql_flexible_database.app[0].name : var.mysql_database_name
}

output "mysql_admin_username" {
  description = "MySQL admin username"
  value       = var.mysql_admin_username
  sensitive   = true
}

# ── Key Vault ─────────────────────────────────────────────────
output "keyvault_name" {
  description = "Name of the Key Vault"
  value       = azurerm_key_vault.main.name
}

output "keyvault_uri" {
  description = "URI of the Key Vault"
  value       = azurerm_key_vault.main.vault_uri
}

# ── Tenant ────────────────────────────────────────────────────
output "tenant_id" {
  description = "Azure AD tenant ID (for SecretProviderClass)"
  value       = data.azurerm_client_config.current.tenant_id
}

# ── Monitoring ────────────────────────────────────────────────
output "application_insights_name" {
  description = "Name of the Application Insights resource"
  value       = azurerm_application_insights.main.name
}

output "application_insights_instrumentation_key" {
  description = "Application Insights instrumentation key"
  value       = azurerm_application_insights.main.instrumentation_key
  sensitive   = true
}

output "application_insights_connection_string" {
  description = "Application Insights connection string"
  value       = azurerm_application_insights.main.connection_string
  sensitive   = true
}

output "log_analytics_workspace_name" {
  description = "Name of the Log Analytics workspace"
  value       = azurerm_log_analytics_workspace.main.name
}

output "log_analytics_workspace_id" {
  description = "ID of the Log Analytics workspace"
  value       = azurerm_log_analytics_workspace.main.id
}
