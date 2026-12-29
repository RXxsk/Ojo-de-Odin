package com.avambella.localai.agent

import android.content.Context
import android.content.SharedPreferences

/**
 * Small persistent store for explicit tool decisions.
 *
 * Missing, malformed, or unknown values always resolve to DENY. This store does not
 * execute tools and does not make ASK equivalent to ALLOW; callers must enforce
 * the returned effect immediately before any tool side effect.
 */
class ToolPermissionStore(context: Context) {
    private val preferences: SharedPreferences =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun get(toolId: String): PermissionEffect {
        if (!ToolPermissionCodec.isValidToolId(toolId)) return PermissionEffect.DENY
        return ToolPermissionCodec.decode(preferences.getString(toolId, null))
    }

    @Synchronized
    fun set(toolId: String, effect: PermissionEffect) {
        require(ToolPermissionCodec.isValidToolId(toolId)) { "Invalid tool identifier" }
        val editor = preferences.edit()
        if (effect == PermissionEffect.DENY) {
            editor.remove(toolId)
        } else {
            editor.putString(toolId, effect.name)
        }
        check(editor.commit()) { "Could not persist tool permission" }
    }

    @Synchronized
    fun remove(toolId: String) {
        if (ToolPermissionCodec.isValidToolId(toolId)) {
            check(preferences.edit().remove(toolId).commit()) {
                "Could not remove tool permission"
            }
        }
    }

    @Synchronized
    fun snapshot(): Map<String, PermissionEffect> =
        preferences.all.mapNotNull { (toolId, raw) ->
            if (!ToolPermissionCodec.isValidToolId(toolId) || raw !is String) return@mapNotNull null
            val effect = ToolPermissionCodec.decode(raw)
            if (effect == PermissionEffect.DENY) null else toolId to effect
        }.toMap()

    @Synchronized
    fun policy(): ToolPermissionPolicy =
        ToolPermissionPolicy(snapshot().map { (id, effect) -> ToolPermission(id, effect) })

    private companion object {
        const val PREFERENCES_NAME = "odin_tool_permissions_v1"
    }
}

/** Pure validation/decoding kept separate so malformed persisted values are testable. */
internal object ToolPermissionCodec {
    private val toolIdPattern = Regex("^[a-zA-Z0-9][a-zA-Z0-9._:/-]{0,127}$")

    fun isValidToolId(toolId: String): Boolean =
        toolId.length in 1..128 && toolIdPattern.matches(toolId)

    fun decode(raw: String?): PermissionEffect =
        raw?.let { runCatching { PermissionEffect.valueOf(it) }.getOrNull() }
            ?: PermissionEffect.DENY
}
