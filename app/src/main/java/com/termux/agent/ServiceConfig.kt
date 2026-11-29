package com.termux.agent

import android.util.Base64

/**
 * Port and password of the locally running OpenCode server.
 */
data class ServiceConfig(val port: Int, val password: String) {

    fun authHeader(): String {
        val raw = "opencode:$password"
        return "Basic " + Base64.encodeToString(raw.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    fun baseUrl(): String = "http://127.0.0.1:$port"

    companion object {
        private val URL_PORT = Regex("""127\.0\.0\.1:(\d+)""")
        private val PASSWORD = Regex(""""password"\s*:\s*"([^"]+)"""")

        /**
         * Parses `opencode service status` output or `service.json`.
         * Returns null when the port or the password is missing.
         */
        fun parse(json: String): ServiceConfig? {
            val port = URL_PORT.find(json)?.groupValues?.get(1)?.toIntOrNull() ?: return null
            val password = PASSWORD.find(json)?.groupValues?.get(1) ?: return null
            return ServiceConfig(port, password)
        }
    }
}
