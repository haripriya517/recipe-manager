# ─────────────────────────────────────────────────────────────
# Input Variables
# ─────────────────────────────────────────────────────────────

variable "resource_group_name" {
  description = "Name of the Azure resource group"
  type        = string
  default     = "rg-recipe-manager"
}

variable "location" {
  description = "Azure region for all resources"
  type        = string
  default     = "westeurope"
}

variable "environment" {
  description = "Environment tag (dev, staging, prod)"
  type        = string
  default     = "prod"

  validation {
    condition     = contains(["dev", "staging", "prod"], var.environment)
    error_message = "Environment must be dev, staging, or prod."
  }
}

# ── AKS (Free Tier) ───────────────────────────────────────────
# Free tier: control plane is free (no SLA).
# Node VM compute is billed separately.
# Standard_D4als_v7: AMD EPYC, 4 vCPUs, 8 GiB RAM
variable "aks_vm_size" {
  description = "VM size for AKS default node pool (Standard_D4als_v7 — 4 vCPUs, 8 GiB RAM)"
  type        = string
  default     = "Standard_D4als_v7"
}

variable "aks_node_count" {
  description = "Fixed node count for AKS (1 for free tier cost optimisation)"
  type        = number
  default     = 1
}

variable "kubernetes_version" {
  description = "Kubernetes version for AKS"
  type        = string
  default     = "1.32"
}

# ── MySQL ─────────────────────────────────────────────────────
variable "deploy_mysql" {
  description = "Whether to deploy MySQL Flexible Server (set false if not available in your subscription/region)"
  type        = bool
  default     = false
}

variable "mysql_admin_username" {
  description = "MySQL administrator username"
  type        = string
  default     = "recipe_admin"
}

variable "mysql_sku" {
  description = "MySQL Flexible Server SKU name (free tier: B_Standard_B1ms)"
  type        = string
  default     = "B_Standard_B1ms"
}

variable "mysql_storage_gb" {
  description = "MySQL storage size in GB (free tier max: 32 GiB)"
  type        = number
  default     = 32
}

variable "mysql_version" {
  description = "MySQL server version"
  type        = string
  default     = "8.0.21"
}

variable "mysql_database_name" {
  description = "Name of the application database"
  type        = string
  default     = "recipe_manager"
}

# ── ACR ───────────────────────────────────────────────────────
variable "acr_sku" {
  description = "Azure Container Registry SKU"
  type        = string
  default     = "Basic"

  validation {
    condition     = contains(["Basic", "Standard", "Premium"], var.acr_sku)
    error_message = "ACR SKU must be Basic, Standard, or Premium."
  }
}

# ── Monitoring ────────────────────────────────────────────────
variable "alert_notification_email" {
  description = "Email address for Azure Monitor alert notifications"
  type        = string
  default     = "ops@example.com"
}

variable "appinsights_daily_cap_gb" {
  description = "Application Insights daily data cap in GB (cost control)"
  type        = number
  default     = 1
}

# ── Tags ──────────────────────────────────────────────────────
variable "tags" {
  description = "Common tags applied to all resources"
  type        = map(string)
  default     = {}
}
