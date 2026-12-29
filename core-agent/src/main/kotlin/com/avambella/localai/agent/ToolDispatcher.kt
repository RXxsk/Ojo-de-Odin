package com.avambella.localai.agent

import kotlinx.coroutines.CancellationException

/** A registered tool implementation. Implementations must validate their own arguments. */
fun interface ToolHandler {
    suspend fun execute(arguments: String): String
}

/** Immutable registry: invalid and duplicate IDs are rejected at construction time. */
class ToolRegistry(handlers: Map<ToolDescriptor, ToolHandler>) {
    private val entries: Map<String, Entry>

    init {
        val byId = LinkedHashMap<String, Entry>()
        handlers.forEach { (descriptor, handler) ->
            require(ToolPermissionCodec.isValidToolId(descriptor.id)) {
                "Invalid tool identifier: ${descriptor.id}"
            }
            require(descriptor.description.isNotBlank()) { "Tool description must not be blank" }
            require(byId.put(descriptor.id, Entry(descriptor, handler)) == null) {
                "Duplicate tool identifier: ${descriptor.id}"
            }
        }
        entries = byId.toMap()
    }

    fun descriptors(): List<ToolDescriptor> = entries.values.map { it.descriptor }

    internal fun find(toolId: String): Entry? = entries[toolId]

    internal data class Entry(val descriptor: ToolDescriptor, val handler: ToolHandler)
}

enum class ToolRejection {
    NOT_REGISTERED,
    PERMISSION_DENIED,
    APPROVAL_REQUIRED,
    INPUT_TOO_LARGE,
    OUTPUT_TOO_LARGE
}

sealed interface ToolExecutionResult {
    data class Completed(val output: String) : ToolExecutionResult
    data class Rejected(val reason: ToolRejection) : ToolExecutionResult
    data object Failed : ToolExecutionResult
}

/**
 * Executes only registered tools whose current policy explicitly evaluates to ALLOW.
 * ASK is returned to the caller for a user approval flow; it never executes inline.
 */
class ToolDispatcher(
    private val registry: ToolRegistry,
    private val maxInputChars: Int = DEFAULT_MAX_INPUT_CHARS,
    private val maxOutputChars: Int = DEFAULT_MAX_OUTPUT_CHARS
) {
    init {
        require(maxInputChars > 0)
        require(maxOutputChars > 0)
    }

    suspend fun execute(
        toolId: String,
        arguments: String,
        policy: ToolPermissionPolicy
    ): ToolExecutionResult {
        val entry = registry.find(toolId)
            ?: return ToolExecutionResult.Rejected(ToolRejection.NOT_REGISTERED)

        when (ToolAuthorizationGate.evaluate(entry.descriptor, policy)) {
            ToolAuthorization.DENIED ->
                return ToolExecutionResult.Rejected(ToolRejection.PERMISSION_DENIED)
            ToolAuthorization.APPROVAL_REQUIRED ->
                return ToolExecutionResult.Rejected(ToolRejection.APPROVAL_REQUIRED)
            ToolAuthorization.ALLOWED -> Unit
        }

        if (arguments.length > maxInputChars) {
            return ToolExecutionResult.Rejected(ToolRejection.INPUT_TOO_LARGE)
        }

        return try {
            val output = entry.handler.execute(arguments)
            if (output.length > maxOutputChars) {
                ToolExecutionResult.Rejected(ToolRejection.OUTPUT_TOO_LARGE)
            } else {
                ToolExecutionResult.Completed(output)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ToolExecutionResult.Failed
        }
    }

    private companion object {
        const val DEFAULT_MAX_INPUT_CHARS = 64 * 1024
        const val DEFAULT_MAX_OUTPUT_CHARS = 64 * 1024
    }
}
