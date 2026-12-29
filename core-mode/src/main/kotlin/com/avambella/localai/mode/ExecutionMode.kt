package com.avambella.localai.mode

/** Explicit execution modes. Offline never falls back to a remote provider. */
enum class ExecutionMode {
    OFFLINE,
    ONLINE
}

/** Centralizes network and privacy rules shared by AI and MCP adapters. */
object ModePolicy {
    fun canUseRemoteServices(mode: ExecutionMode, hasInternet: Boolean): Boolean =
        mode == ExecutionMode.ONLINE && hasInternet

    /** Local content may leave the device only after separate, explicit consent. */
    fun canTransmitLocalData(userGrantedConsent: Boolean): Boolean = userGrantedConsent

    /** A lost connection does not silently change the user's selected mode. */
    fun effectiveMode(selected: ExecutionMode, hasInternet: Boolean): ExecutionMode =
        if (selected == ExecutionMode.ONLINE && !hasInternet) ExecutionMode.OFFLINE else selected
}
