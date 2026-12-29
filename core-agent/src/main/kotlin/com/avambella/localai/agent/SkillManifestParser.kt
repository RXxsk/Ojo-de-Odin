package com.avambella.localai.agent

/**
 * Deliberately small SKILL.md front-matter reader.
 *
 * It accepts only two scalar metadata keys (name and description). The Markdown body
 * remains inert content: importing a skill never executes scripts or embedded code.
 */
data class ParsedSkillManifest(
    val id: String,
    val name: String,
    val description: String,
    val instructions: String
)

object SkillManifestParser {
    const val MAX_FILE_CHARS = 256 * 1024
    private val idPattern = Regex("^[a-z0-9][a-z0-9_-]{0,63}$")

    fun parse(id: String, source: String): ParsedSkillManifest {
        require(idPattern.matches(id)) { "Invalid skill identifier" }
        require(source.length <= MAX_FILE_CHARS) { "Skill file exceeds the size limit" }
        require(source.startsWith("---" + 10.toChar()) || source.startsWith("---" + 13.toChar() + 10.toChar())) {
            "SKILL.md must start with YAML front matter"
        }

        val firstLineEnd = source.indexOf('\n')
        require(firstLineEnd >= 0) { "Skill front matter is incomplete" }
        val closing = Regex("(?m)^---[ \\t]*\\r?$").find(source, firstLineEnd + 1)
            ?: throw IllegalArgumentException("Skill front matter is not closed")
        val metadataText = source.substring(firstLineEnd + 1, closing.range.first)
        val metadata = parseScalarMetadata(metadataText)
        val name = metadata["name"]?.trim().orEmpty()
        val description = metadata["description"]?.trim().orEmpty()
        require(name.isNotBlank() && name.length <= 80) { "Skill name is missing or too long" }
        require(description.isNotBlank() && description.length <= 500) {
            "Skill description is missing or too long"
        }

        val bodyStart = source.indexOf('\n', closing.range.last + 1)
        val instructions = if (bodyStart < 0) "" else source.substring(bodyStart + 1).trim()
        require(instructions.isNotBlank()) { "Skill instructions are empty" }
        return ParsedSkillManifest(id, name, description, instructions)
    }

    private fun parseScalarMetadata(text: String): Map<String, String> {
        val values = linkedMapOf<String, String>()
        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            val separator = line.indexOf(':')
            require(separator > 0) { "Unsupported SKILL.md metadata syntax" }
            val key = line.substring(0, separator).trim()
            require(key == "name" || key == "description") { "Unsupported skill metadata key: $key" }
            require(!values.containsKey(key)) { "Duplicate skill metadata key: $key" }
            var value = line.substring(separator + 1).trim()
            if (value.length >= 2 &&
                ((value.first() == '"' && value.last() == '"') ||
                 (value.first() == '\'' && value.last() == '\''))
            ) {
                value = value.substring(1, value.length - 1)
            }
            require(value.isNotBlank()) { "Skill metadata value cannot be empty" }
            values[key] = value
        }
        return values
    }
}
