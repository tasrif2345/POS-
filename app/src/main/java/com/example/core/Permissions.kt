package com.example.core

enum class UserRole {
    OWNER,
    MANAGER,
    CASHIER
}

enum class PosPermission {
    SELL_AND_COLLECT,
    DISCOUNT_OR_PRICE_CHANGE,
    RETURN_OR_VOID,
    PURCHASES_AND_STOCK_ADJUST,
    VIEW_COST_AND_PROFIT,
    VIEW_OPERATIONAL_REPORTS,
    MANAGE_USERS_SETTINGS_BACKUP,
    MANAGE_ACCOUNTS,
    MANAGE_EXPENSES,
    DAY_CLOSING
}

class PermissionDeniedException(
    val permission: PosPermission,
    message: String = "Permission denied: ${permission.name}"
) : SecurityException(message)

data class RoleActor(
    val userId: String,
    val name: String,
    val role: UserRole,
    val maxDiscountBps: Int,
    val canSeeCostProfit: Boolean
)

/**
 * Domain-layer RBAC enforcement matching the Loos POS permission matrix.
 * Always enforced inside Repository methods as well as reflected in the UI.
 */
object PermissionPolicy {
    fun hasPermission(actor: RoleActor, permission: PosPermission): Boolean {
        return when (permission) {
            PosPermission.SELL_AND_COLLECT -> true
            PosPermission.DISCOUNT_OR_PRICE_CHANGE -> true // Cashiers checked against maxDiscountBps
            PosPermission.RETURN_OR_VOID -> actor.role == UserRole.OWNER || actor.role == UserRole.MANAGER
            PosPermission.PURCHASES_AND_STOCK_ADJUST -> actor.role == UserRole.OWNER || actor.role == UserRole.MANAGER
            PosPermission.VIEW_OPERATIONAL_REPORTS -> actor.role == UserRole.OWNER || actor.role == UserRole.MANAGER
            PosPermission.VIEW_COST_AND_PROFIT -> when (actor.role) {
                UserRole.OWNER -> true
                UserRole.MANAGER -> actor.canSeeCostProfit
                UserRole.CASHIER -> false
            }
            PosPermission.MANAGE_USERS_SETTINGS_BACKUP -> actor.role == UserRole.OWNER
            PosPermission.MANAGE_ACCOUNTS -> actor.role == UserRole.OWNER
            PosPermission.MANAGE_EXPENSES -> actor.role == UserRole.OWNER || actor.role == UserRole.MANAGER
            PosPermission.DAY_CLOSING -> true
        }
    }

    fun requirePermission(actor: RoleActor, permission: PosPermission) {
        if (!hasPermission(actor, permission)) {
            throw PermissionDeniedException(permission)
        }
    }

    /** Only an existing Owner (or initial setup when no Owner exists) may assign the OWNER role. */
    fun canAssignRole(requestedRole: UserRole, actor: RoleActor?, ownerAlreadyExists: Boolean): Boolean {
        if (requestedRole != UserRole.OWNER) return true
        if (!ownerAlreadyExists) return true
        return actor?.role == UserRole.OWNER
    }

    fun requireCanAssignRole(requestedRole: UserRole, actor: RoleActor?, ownerAlreadyExists: Boolean) {
        if (!canAssignRole(requestedRole, actor, ownerAlreadyExists)) {
            throw PermissionDeniedException(
                PosPermission.MANAGE_ACCOUNTS,
                "Only an authorized Owner can assign the Owner role"
            )
        }
    }

    fun requireDiscountAllowed(actor: RoleActor, effectiveDiscountBps: Int, hasApproval: Boolean) {
        if (actor.role == UserRole.OWNER || actor.role == UserRole.MANAGER || hasApproval) return
        if (effectiveDiscountBps > actor.maxDiscountBps) {
            throw PermissionDeniedException(
                PosPermission.DISCOUNT_OR_PRICE_CHANGE,
                "Discount exceeds cashier limit (${actor.maxDiscountBps / 100}%)"
            )
        }
    }
}
