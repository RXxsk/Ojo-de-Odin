package com.avambella.localai.agent

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

/**
 * Persists provider configuration without secrets. Credentials are stored only in
 * AndroidCredentialVault; this registry contains opaque credential references.
 */
class ProviderRegistry(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "odin_provider_registry_v1",
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun list(): List<ApiProvider> {
        val raw = preferences.getString(KEY_PROVIDERS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    runCatching { decode(array.getJSONObject(index)) }
                        .getOrNull()?.let(::add)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun get(id: String): ApiProvider? = list().firstOrNull { it.id == id }

    @Synchronized
    fun save(provider: ApiProvider) {
        validate(provider)
        val providers = list().filterNot { it.id == provider.id } + provider
        val encoded = JSONArray().apply {
            providers.forEach { put(encode(it)) }
        }.toString()
        check(preferences.edit().putString(KEY_PROVIDERS, encoded).commit()) {
            "Unable to persist provider configuration"
        }
    }

    @Synchronized
    fun delete(id: String): Boolean {
        if (!ID_PATTERN.matches(id)) return false
        val current = list()
        if (current.none { it.id == id }) return false
        val encoded = JSONArray().apply {
            current.filterNot { it.id == id }.forEach { put(encode(it)) }
        }.toString()
        return preferences.edit().putString(KEY_PROVIDERS, encoded).commit()
    }

    private fun validate(provider: ApiProvider) {
        require(ID_PATTERN.matches(provider.id)) { "Invalid provider id" }
        require(provider.displayName.isNotBlank() && provider.displayName.length <= 80) {
            "Invalid provider display name"
        }
        val uri = try { URI(provider.baseUrl.trim()) } catch (_: Exception) {
            throw IllegalArgumentException("Provider URL is invalid")
        }
        require(uri.scheme.equals("https", ignoreCase = true)) { "Provider URL must use HTTPS" }
        require(!uri.host.isNullOrBlank() && uri.userInfo == null && uri.query == null && uri.fragment == null) {
            "Provider URL must not contain credentials, query, or fragment"
        }
        require(provider.models.size <= 100) { "Too many provider models" }
        require(provider.models.all { model ->
            model.id.isNotBlank() && model.id.length <= 160 &&
                model.displayName.isNotBlank() && model.displayName.length <= 120 &&
                (model.contextWindow == null || model.contextWindow in 1..2_000_000) &&
                (model.maxOutputTokens == null || model.maxOutputTokens in 1..1_000_000)
        }) { "Invalid provider model configuration" }
        require(provider.auth != ProviderAuth.BEARER || !provider.credentialRef.isNullOrBlank()) {
            "Bearer authentication requires a vault reference"
        }
        require(provider.auth != ProviderAuth.API_KEY_HEADER || !provider.credentialRef.isNullOrBlank()) {
            "API-key authentication requires a vault reference"
        }
    }

    private fun encode(provider: ApiProvider) = JSONObject().apply {
        put("id", provider.id)
        put("displayName", provider.displayName)
        put("baseUrl", provider.baseUrl)
        put("protocol", provider.protocol.name)
        put("auth", provider.auth.name)
        put("credentialRef", provider.credentialRef ?: JSONObject.NULL)
        put("enabled", provider.enabled)
        put("models", JSONArray().apply {
            provider.models.forEach { model ->
                put(JSONObject().apply {
                    put("id", model.id)
                    put("displayName", model.displayName)
                    put("contextWindow", model.contextWindow ?: JSONObject.NULL)
                    put("maxOutputTokens", model.maxOutputTokens ?: JSONObject.NULL)
                    put("supportsStreaming", model.supportsStreaming)
                    put("supportsTools", model.supportsTools)
                })
            }
        })
    }

    private fun decode(json: JSONObject): ApiProvider {
        val modelsJson = json.optJSONArray("models") ?: JSONArray()
        val models = buildList {
            for (index in 0 until modelsJson.length()) {
                val model = modelsJson.getJSONObject(index)
                add(
                    ProviderModel(
                        id = model.getString("id"),
                        displayName = model.getString("displayName"),
                        contextWindow = model.nullableInt("contextWindow"),
                        maxOutputTokens = model.nullableInt("maxOutputTokens"),
                        supportsStreaming = model.optBoolean("supportsStreaming", false),
                        supportsTools = model.optBoolean("supportsTools", false)
                    )
                )
            }
        }
        return ApiProvider(
            id = json.getString("id"),
            displayName = json.getString("displayName"),
            baseUrl = json.getString("baseUrl"),
            protocol = ProviderProtocol.valueOf(json.getString("protocol")),
            auth = ProviderAuth.valueOf(json.getString("auth")),
            credentialRef = json.optString("credentialRef").takeUnless { it.isBlank() || it == "null" },
            models = models,
            enabled = json.optBoolean("enabled", true)
        )
    }

    private fun JSONObject.nullableInt(key: String): Int? =
        if (isNull(key) || !has(key)) null else optInt(key).takeIf { it > 0 }

    private companion object {
        const val KEY_PROVIDERS = "providers_json"
        val ID_PATTERN = Regex("^[a-zA-Z0-9][a-zA-Z0-9._-]{0,63}$")
    }
}
