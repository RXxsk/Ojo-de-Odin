package com.avambella.localai.mode

enum class ExecutionMode { OFFLINE, ONLINE }

object ModePolicy {
    fun canUseRemoteServices(mode: ExecutionMode, hasInternet: Boolean): Boolean = mode == ExecutionMode.ONLINE && hasInternet
    fun canTransmitLocalData(userGrantedConsent: Boolean): Boolean = userGrantedConsent
    fun effectiveMode(selected: ExecutionMode, hasInternet: Boolean): ExecutionMode =
        if (selected == ExecutionMode.ONLINE && !hasInternet) ExecutionMode.OFFLINE else selected
}
