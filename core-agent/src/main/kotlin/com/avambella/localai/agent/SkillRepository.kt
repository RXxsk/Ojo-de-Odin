package com.avambella.localai.agent

import android.content.Context
import java.io.File
import java.io.IOException
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Private, bounded storage for imported SKILL.md files.
 * Skills are instruction documents only; this repository never executes embedded code.
 */
class SkillRepository(context: Context) {
    private val root = File(context.applicationContext.filesDir, "skills")
    private val preferences = context.applicationContext.getSharedPreferences(
        "odin_skill_settings",
        Context.MODE_PRIVATE
    )

    @Synchronized
    @Throws(IOException::class, IllegalArgumentException::class)
    fun importSkill(id: String, source: String): SkillDescriptor {
        val parsed = SkillManifestParser.parse(id, source)
        if (!root.exists() && !root.mkdirs()) throw IOException("Unable to create skills directory")
        val directory = File(root, parsed.id)
        if (!directory.canonicalFile.toPath().startsWith(root.canonicalFile.toPath())) {
            throw IllegalArgumentException("Invalid skill destination")
        }
        if (!directory.exists() && !directory.mkdirs()) throw IOException("Unable to create skill directory")

        val destination = File(directory, SKILL_FILE)
        val temporary = File(directory, "$SKILL_FILE.tmp")
        try {
            FileOutputStream(temporary).use { output ->
                output.write(source.toByteArray(Charsets.UTF_8))
                output.flush()
                output.fd.sync()
            }
            try {
                Files.move(
                    temporary.toPath(),
                    destination.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING
                )
            } catch (_: AtomicMoveNotSupportedException) {
                // Same-directory replacement remains non-destructive on filesystems
                // that do not expose atomic moves.
                Files.move(
                    temporary.toPath(),
                    destination.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
                )
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
        val enabled = preferences.getBoolean(parsed.id, true)
        return SkillDescriptor(parsed.id, parsed.name, parsed.description, SkillSource.IMPORTED, enabled)
    }

    @Synchronized
    fun listSkills(): List<SkillDescriptor> {
        if (!root.isDirectory) return emptyList()
        return root.listFiles()
            ?.asSequence()
            ?.filter { it.isDirectory }
            ?.mapNotNull { directory ->
                val file = File(directory, SKILL_FILE)
                if (!file.isFile || file.length() > SkillManifestParser.MAX_FILE_CHARS * 4L) {
                    null
                } else {
                    runCatching {
                        val parsed = SkillManifestParser.parse(
                            directory.name,
                            file.readText(Charsets.UTF_8)
                        )
                        SkillDescriptor(
                            parsed.id,
                            parsed.name,
                            parsed.description,
                            SkillSource.IMPORTED,
                            preferences.getBoolean(parsed.id, true)
                        )
                    }.getOrNull()
                }
            }
            ?.sortedBy { it.name.lowercase() }
            ?.toList()
            ?: emptyList()
    }

    @Synchronized
    fun readInstructions(id: String): String? {
        if (!ID_PATTERN.matches(id)) return null
        if (!preferences.getBoolean(id, true)) return null
        val file = File(File(root, id), SKILL_FILE)
        if (!file.isFile || file.length() > SkillManifestParser.MAX_FILE_CHARS * 4L) return null
        return runCatching {
            SkillManifestParser.parse(id, file.readText(Charsets.UTF_8)).instructions
        }.getOrNull()
    }

    @Synchronized
    fun setEnabled(id: String, enabled: Boolean): Boolean {
        if (!ID_PATTERN.matches(id) || !File(File(root, id), SKILL_FILE).isFile) return false
        return preferences.edit().putBoolean(id, enabled).commit()
    }

    @Synchronized
    fun delete(id: String): Boolean {
        if (!ID_PATTERN.matches(id)) return false
        val directory = File(root, id)
        if (!directory.exists()) return false
        val deleted = directory.deleteRecursively()
        if (deleted) preferences.edit().remove(id).commit()
        return deleted
    }

    private companion object {
        const val SKILL_FILE = "SKILL.md"
        val ID_PATTERN = Regex("^[a-z0-9][a-z0-9_-]{0,63}$")
    }
}
