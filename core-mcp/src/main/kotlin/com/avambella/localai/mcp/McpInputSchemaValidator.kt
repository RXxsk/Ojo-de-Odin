package com.avambella.localai.mcp

import org.json.JSONArray
import org.json.JSONObject

/**
 * Defensive validator for the JSON Schema subset commonly emitted by MCP tools.
 * Unsupported validation keywords fail closed rather than silently weakening a schema.
 */
object McpInputSchemaValidator {
    private const val MAX_DEPTH = 16
    private const val MAX_SCHEMA_CHARS = 64 * 1024
    private const val MAX_ARGUMENT_CHARS = 64 * 1024

    private val supportedKeywords = setOf(
        "type", "properties", "required", "additionalProperties", "enum",
        "minLength", "maxLength", "minimum", "maximum", "minItems", "maxItems",
        "items", "description", "title", "\$schema"
    )

    fun validate(schemaJson: String, argumentsJson: String) {
        require(schemaJson.length in 1..MAX_SCHEMA_CHARS) { "Invalid MCP input schema size" }
        require(argumentsJson.length <= MAX_ARGUMENT_CHARS) { "MCP tool arguments exceed size limit" }
        val schema = JSONObject(schemaJson)
        require(isValidSchema(schema, 0)) { "MCP tool supplied an unsupported or malformed input schema" }
        val arguments = JSONObject(argumentsJson)
        require(validateValue(arguments, schema, 0)) { "MCP tool arguments do not match the input schema" }
    }

    private fun isValidSchema(schema: JSONObject, depth: Int): Boolean {
        if (depth > MAX_DEPTH) return false
        val keys = schema.keys()
        while (keys.hasNext()) if (keys.next() !in supportedKeywords) return false

        if (schema.has("type")) {
            val type = schema.opt("type")
            if (type !is String || type !in setOf("object", "array", "string", "number", "integer", "boolean", "null")) return false
        }
        if (schema.has("properties")) {
            val properties = schema.optJSONObject("properties") ?: return false
            val names = properties.keys()
            while (names.hasNext()) {
                val child = properties.optJSONObject(names.next()) ?: return false
                if (!isValidSchema(child, depth + 1)) return false
            }
        }
        if (schema.has("required")) {
            val required = schema.optJSONArray("required") ?: return false
            val seen = HashSet<String>()
            for (i in 0 until required.length()) {
                val name = required.opt(i) as? String ?: return false
                if (name.isBlank() || !seen.add(name)) return false
            }
        }
        if (schema.has("additionalProperties") && schema.opt("additionalProperties") !is Boolean) return false
        if (schema.has("enum") && schema.optJSONArray("enum") == null) return false
        if (schema.has("items")) {
            val items = schema.optJSONObject("items") ?: return false
            if (!isValidSchema(items, depth + 1)) return false
        }
        for (key in listOf("minLength", "maxLength", "minItems", "maxItems")) {
            if (schema.has(key)) {
                val value = schema.opt(key) as? Number ?: return false
                if (value.toDouble() < 0 || value.toDouble() % 1.0 != 0.0) return false
            }
        }
        for (key in listOf("minimum", "maximum")) {
            if (schema.has(key) && schema.opt(key) !is Number) return false
        }
        if (schema.has("minLength") && schema.has("maxLength") &&
            schema.optInt("minLength") > schema.optInt("maxLength")) return false
        if (schema.has("minItems") && schema.has("maxItems") &&
            schema.optInt("minItems") > schema.optInt("maxItems")) return false
        if (schema.has("minimum") && schema.has("maximum") &&
            schema.optDouble("minimum") > schema.optDouble("maximum")) return false
        return true
    }

    private fun validateValue(value: Any, schema: JSONObject, depth: Int): Boolean {
        if (depth > MAX_DEPTH) return false
        val keys = schema.keys()
        while (keys.hasNext()) if (keys.next() !in supportedKeywords) return false

        val type = schema.optString("type", "")
        if (type.isNotEmpty() && !matchesType(value, type)) return false

        val enum = schema.optJSONArray("enum")
        if (enum != null && (0 until enum.length()).none { jsonEquals(value, enum.opt(it)) }) return false

        when (value) {
            is JSONObject -> {
                val properties = schema.optJSONObject("properties")
                val required = schema.optJSONArray("required")
                if (required != null) {
                    for (i in 0 until required.length()) {
                        val name = required.optString(i)
                        if (name.isBlank() || !value.has(name)) return false
                    }
                }
                val additional = schema.opt("additionalProperties")
                if (additional is Boolean && !additional) {
                    val names = value.keys()
                    while (names.hasNext()) {
                        val name = names.next()
                        if (properties == null || !properties.has(name)) return false
                    }
                } else if (additional != null && additional !is Boolean) {
                    return false
                }
                if (properties != null) {
                    val names = properties.keys()
                    while (names.hasNext()) {
                        val name = names.next()
                        if (value.has(name) && !validateValue(value.get(name), properties.getJSONObject(name), depth + 1)) {
                            return false
                        }
                    }
                }
            }
            is JSONArray -> {
                if (value.length() < schema.optInt("minItems", 0)) return false
                if (schema.has("maxItems") && value.length() > schema.optInt("maxItems")) return false
                val itemSchema = schema.optJSONObject("items")
                if (itemSchema != null) {
                    for (i in 0 until value.length()) {
                        if (!validateValue(value.get(i), itemSchema, depth + 1)) return false
                    }
                } else if (schema.has("items")) return false
            }
            is String -> {
                if (value.length < schema.optInt("minLength", 0)) return false
                if (schema.has("maxLength") && value.length > schema.optInt("maxLength")) return false
            }
            is Number -> {
                val number = value.toDouble()
                if (schema.has("minimum") && number < schema.optDouble("minimum")) return false
                if (schema.has("maximum") && number > schema.optDouble("maximum")) return false
            }
        }
        return true
    }

    private fun matchesType(value: Any, type: String): Boolean = when (type) {
        "object" -> value is JSONObject
        "array" -> value is JSONArray
        "string" -> value is String
        "number" -> value is Number
        "integer" -> value is Number && value.toDouble() % 1.0 == 0.0
        "boolean" -> value is Boolean
        "null" -> value == JSONObject.NULL
        else -> false
    }

    private fun jsonEquals(left: Any, right: Any?): Boolean {
        if (left is Number && right is Number) return left.toDouble() == right.toDouble()
        return left == right
    }
}
