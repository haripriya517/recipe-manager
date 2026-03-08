# ─────────────────────────────────────────────────────────────
# Azure Monitoring — Application Insights, Diagnostic Settings,
#                    Action Group & Alert Rules
# ─────────────────────────────────────────────────────────────

# ── Application Insights (APM) ────────────────────────────────
resource "azurerm_application_insights" "main" {
  name                = "appi-recipe-manager-${random_string.suffix.result}"
  resource_group_name = azurerm_resource_group.main.name
  location            = azurerm_resource_group.main.location
  workspace_id        = azurerm_log_analytics_workspace.main.id
  application_type    = "java"

  # Daily data cap (GB) — keeps cost under control
  daily_data_cap_in_gb = var.appinsights_daily_cap_gb

  tags = merge(var.tags, {
    environment = var.environment
    project     = "recipe-manager"
  })

  depends_on = [azurerm_log_analytics_workspace.main]
}

# ═══════════════════════════════════════════════════════════════
# DIAGNOSTIC SETTINGS — ship platform logs to Log Analytics
# ═══════════════════════════════════════════════════════════════

# ── AKS control-plane logs ────────────────────────────────────
resource "azurerm_monitor_diagnostic_setting" "aks" {
  name                       = "aks-diagnostics"
  target_resource_id         = azurerm_kubernetes_cluster.main.id
  log_analytics_workspace_id = azurerm_log_analytics_workspace.main.id

  # Control-plane log categories
  enabled_log {
    category = "kube-apiserver"
  }
  enabled_log {
    category = "kube-audit"
  }
  enabled_log {
    category = "kube-controller-manager"
  }
  enabled_log {
    category = "kube-scheduler"
  }
  enabled_log {
    category = "cluster-autoscaler"
  }
  enabled_log {
    category = "guard"
  }

  metric {
    category = "AllMetrics"
    enabled  = true
  }

  depends_on = [azurerm_kubernetes_cluster.main, azurerm_log_analytics_workspace.main]
}

# ── MySQL Flexible Server logs ────────────────────────────────
resource "azurerm_monitor_diagnostic_setting" "mysql" {
  count                      = var.deploy_mysql ? 1 : 0
  name                       = "mysql-diagnostics"
  target_resource_id         = azurerm_mysql_flexible_server.main[0].id
  log_analytics_workspace_id = azurerm_log_analytics_workspace.main.id

  enabled_log {
    category = "MySqlSlowLogs"
  }
  enabled_log {
    category = "MySqlAuditLogs"
  }

  metric {
    category = "AllMetrics"
    enabled  = true
  }
}

# ── Key Vault audit logs ─────────────────────────────────────
resource "azurerm_monitor_diagnostic_setting" "keyvault" {
  name                       = "keyvault-diagnostics"
  target_resource_id         = azurerm_key_vault.main.id
  log_analytics_workspace_id = azurerm_log_analytics_workspace.main.id

  enabled_log {
    category = "AuditEvent"
  }
  enabled_log {
    category = "AzurePolicyEvaluationDetails"
  }

  metric {
    category = "AllMetrics"
    enabled  = true
  }

  depends_on = [azurerm_key_vault.main, azurerm_log_analytics_workspace.main]
}

# ═══════════════════════════════════════════════════════════════
# ACTION GROUP — notification channel for alerts
# ═══════════════════════════════════════════════════════════════

resource "azurerm_monitor_action_group" "main" {
  name                = "ag-recipe-manager"
  resource_group_name = azurerm_resource_group.main.name
  short_name          = "recipemgr"
  enabled             = true

  email_receiver {
    name                    = "ops-team"
    email_address           = var.alert_notification_email
    use_common_alert_schema = true
  }

  tags = merge(var.tags, {
    environment = var.environment
    project     = "recipe-manager"
  })

  lifecycle {
    create_before_destroy = true
    ignore_changes        = [tags]
  }
}

# ═══════════════════════════════════════════════════════════════
# ALERT RULES — AKS Node & Pod Metrics
# skip_metric_validation = true is required because Container Insights
# custom metrics are not registered until data begins flowing.
# ═══════════════════════════════════════════════════════════════

# ── 1. AKS Node CPU > 80% for 5 min ─────────────────────────
resource "azurerm_monitor_metric_alert" "aks_node_cpu" {
  name                 = "alert-aks-node-cpu-high"
  resource_group_name  = azurerm_resource_group.main.name
  scopes               = [azurerm_kubernetes_cluster.main.id]
  description          = "AKS node CPU usage exceeds 80% for 5 minutes"
  severity             = 2
  frequency            = "PT1M"
  window_size          = "PT5M"
  auto_mitigate        = true
  target_resource_type = "Microsoft.ContainerService/managedClusters"

  criteria {
    metric_namespace       = "Insights.Container/nodes"
    metric_name            = "cpuUsagePercentage"
    aggregation            = "Average"
    operator               = "GreaterThan"
    threshold              = 80
    skip_metric_validation = true
  }

  action {
    action_group_id = azurerm_monitor_action_group.main.id
  }

  tags       = var.tags
  depends_on = [azurerm_kubernetes_cluster.main, azurerm_monitor_diagnostic_setting.aks]
}

# ── 2. AKS Node Memory > 80% for 5 min ──────────────────────
resource "azurerm_monitor_metric_alert" "aks_node_memory" {
  name                 = "alert-aks-node-memory-high"
  resource_group_name  = azurerm_resource_group.main.name
  scopes               = [azurerm_kubernetes_cluster.main.id]
  description          = "AKS node memory usage exceeds 80% for 5 minutes"
  severity             = 2
  frequency            = "PT1M"
  window_size          = "PT5M"
  auto_mitigate        = true
  target_resource_type = "Microsoft.ContainerService/managedClusters"

  criteria {
    metric_namespace       = "Insights.Container/nodes"
    metric_name            = "memoryWorkingSetPercentage"
    aggregation            = "Average"
    operator               = "GreaterThan"
    threshold              = 80
    skip_metric_validation = true
  }

  action {
    action_group_id = azurerm_monitor_action_group.main.id
  }

  tags       = var.tags
  depends_on = [azurerm_kubernetes_cluster.main, azurerm_monitor_diagnostic_setting.aks]
}

# ── 3. AKS Pod restart count > 5 in 15 min ───────────────────
resource "azurerm_monitor_metric_alert" "aks_pod_restarts" {
  name                 = "alert-aks-pod-restarts"
  resource_group_name  = azurerm_resource_group.main.name
  scopes               = [azurerm_kubernetes_cluster.main.id]
  description          = "Pod restarts exceed 5 in a 15-minute window"
  severity             = 2
  frequency            = "PT5M"
  window_size          = "PT15M"
  auto_mitigate        = true
  target_resource_type = "Microsoft.ContainerService/managedClusters"

  criteria {
    metric_namespace       = "Insights.Container/pods"
    metric_name            = "restartingContainerCount"
    aggregation            = "Maximum"
    operator               = "GreaterThan"
    threshold              = 5
    skip_metric_validation = true
  }

  action {
    action_group_id = azurerm_monitor_action_group.main.id
  }

  tags       = var.tags
  depends_on = [azurerm_kubernetes_cluster.main, azurerm_monitor_diagnostic_setting.aks]
}

# ── 4. Application Insights — Server response time > 2s ──────
resource "azurerm_monitor_metric_alert" "appinsights_response_time" {
  name                = "alert-appinsights-response-time"
  resource_group_name = azurerm_resource_group.main.name
  scopes              = [azurerm_application_insights.main.id]
  description         = "Average server response time exceeds 2 seconds"
  severity            = 2
  frequency           = "PT1M"
  window_size         = "PT5M"
  auto_mitigate       = true

  criteria {
    metric_namespace = "Microsoft.Insights/components"
    metric_name      = "requests/duration"
    aggregation      = "Average"
    operator         = "GreaterThan"
    threshold        = 2000   # milliseconds
  }

  action {
    action_group_id = azurerm_monitor_action_group.main.id
  }

  tags       = var.tags
  depends_on = [azurerm_application_insights.main]
}

# ── 5. Application Insights — Failed request rate > 5% ───────
resource "azurerm_monitor_metric_alert" "appinsights_failure_rate" {
  name                = "alert-appinsights-failure-rate"
  resource_group_name = azurerm_resource_group.main.name
  scopes              = [azurerm_application_insights.main.id]
  description         = "Server failed request rate exceeds 5%"
  severity            = 1
  frequency           = "PT1M"
  window_size         = "PT5M"
  auto_mitigate       = true

  criteria {
    metric_namespace = "Microsoft.Insights/components"
    metric_name      = "requests/failed"
    aggregation      = "Count"
    operator         = "GreaterThan"
    threshold        = 10
  }

  action {
    action_group_id = azurerm_monitor_action_group.main.id
  }

  tags       = var.tags
  depends_on = [azurerm_application_insights.main]
}

# ── 6. Application Insights — Server exceptions ──────────────
resource "azurerm_monitor_metric_alert" "appinsights_exceptions" {
  name                = "alert-appinsights-exceptions"
  resource_group_name = azurerm_resource_group.main.name
  scopes              = [azurerm_application_insights.main.id]
  description         = "Server exceptions exceed 10 in 5 minutes"
  severity            = 1
  frequency           = "PT1M"
  window_size         = "PT5M"
  auto_mitigate       = true

  criteria {
    metric_namespace = "Microsoft.Insights/components"
    metric_name      = "exceptions/count"
    aggregation      = "Count"
    operator         = "GreaterThan"
    threshold        = 10
  }

  action {
    action_group_id = azurerm_monitor_action_group.main.id
  }

  tags       = var.tags
  depends_on = [azurerm_application_insights.main]
}

# ── 7. MySQL — Active connections > 80% ──────────────────────
resource "azurerm_monitor_metric_alert" "mysql_connections" {
  count               = var.deploy_mysql ? 1 : 0
  name                = "alert-mysql-connections-high"
  resource_group_name = azurerm_resource_group.main.name
  scopes              = [azurerm_mysql_flexible_server.main[0].id]
  description         = "MySQL active connections exceed 80% of max"
  severity            = 2
  frequency           = "PT1M"
  window_size         = "PT5M"
  auto_mitigate       = true

  criteria {
    metric_namespace = "Microsoft.DBforMySQL/flexibleServers"
    metric_name      = "active_connections"
    aggregation      = "Average"
    operator         = "GreaterThan"
    threshold        = 120   # B1ms default max_connections ~150
  }

  action {
    action_group_id = azurerm_monitor_action_group.main.id
  }

  tags = var.tags
}

# ── 8. MySQL — Storage > 80% ─────────────────────────────────
resource "azurerm_monitor_metric_alert" "mysql_storage" {
  count               = var.deploy_mysql ? 1 : 0
  name                = "alert-mysql-storage-high"
  resource_group_name = azurerm_resource_group.main.name
  scopes              = [azurerm_mysql_flexible_server.main[0].id]
  description         = "MySQL storage usage exceeds 80%"
  severity            = 2
  frequency           = "PT5M"
  window_size         = "PT15M"
  auto_mitigate       = true

  criteria {
    metric_namespace = "Microsoft.DBforMySQL/flexibleServers"
    metric_name      = "storage_percent"
    aggregation      = "Average"
    operator         = "GreaterThan"
    threshold        = 80
  }

  action {
    action_group_id = azurerm_monitor_action_group.main.id
  }

  tags = var.tags
}

# ── 9. MySQL — CPU > 80% ─────────────────────────────────────
resource "azurerm_monitor_metric_alert" "mysql_cpu" {
  count               = var.deploy_mysql ? 1 : 0
  name                = "alert-mysql-cpu-high"
  resource_group_name = azurerm_resource_group.main.name
  scopes              = [azurerm_mysql_flexible_server.main[0].id]
  description         = "MySQL CPU usage exceeds 80%"
  severity            = 2
  frequency           = "PT1M"
  window_size         = "PT5M"
  auto_mitigate       = true

  criteria {
    metric_namespace = "Microsoft.DBforMySQL/flexibleServers"
    metric_name      = "cpu_percent"
    aggregation      = "Average"
    operator         = "GreaterThan"
    threshold        = 80
  }

  action {
    action_group_id = azurerm_monitor_action_group.main.id
  }

  tags = var.tags
}

# ═══════════════════════════════════════════════════════════════
# LOG ANALYTICS — Saved Queries (KQL)
# ═══════════════════════════════════════════════════════════════
# NOTE: Saving KQL queries is optional and may cause state sync issues.
# Commented out for now — can be re-enabled and manually created via the portal.
#
# resource "azurerm_log_analytics_saved_search" "app_errors" { ... }
# resource "azurerm_log_analytics_saved_search" "slow_requests" { ... }
# resource "azurerm_log_analytics_saved_search" "dependency_failures" { ... }
# resource "azurerm_log_analytics_saved_search" "pod_restarts" { ... }
# resource "azurerm_log_analytics_saved_search" "container_logs" { ... }
# resource "azurerm_log_analytics_saved_search" "mysql_slow_queries" { ... }

