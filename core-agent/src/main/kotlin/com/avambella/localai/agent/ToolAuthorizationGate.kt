package com.avambella.localai.agent

/**
 * Central fail-closed authorization check for future tool dispatchers.
 *
 * Callers must invoke this immediately before a tool side effect. This class deliberately
 * does not execute tools or convert ASK into permission; an approval UI must obtain an
 * explicit user decision and persist it before a later authorization check can return ALLOW.
 */
enum class ToolAuthorization {
    ALLOWED,
    APPROVAL_REQUIRED,
    DENIED
}

object ToolAuthorizationGate {
    fun evaluate(tool: ToolDescriptor, policy: ToolPermissionPolicy): ToolAuthorization {
        if (!ToolPermissionCodec.isValidToolId(tool.id)) return ToolAuthorization.DENIED
        return when (policy.evaluate(tool.id)) {
            PermissionEffect.ALLOW -> ToolAuthorization.ALLOWED
            PermissionEffect.ASK -> ToolAuthorization.APPROVAL_REQUIRED
            PermissionEffect.DENY -> ToolAuthorization.DENIED
        }
    }
}
