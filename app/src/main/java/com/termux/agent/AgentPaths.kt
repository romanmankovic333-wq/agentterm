package com.termux.agent

import com.termux.shared.termux.TermuxConstants
import java.io.File

/**
 * Paths of the AgentTerm runtime inside the app's private data directory.
 */
object AgentPaths {
    fun prefix(): String = TermuxConstants.TERMUX_PREFIX_DIR_PATH

    fun home(): String = TermuxConstants.TERMUX_HOME_DIR_PATH

    fun bin(name: String): File = File(prefix(), "bin/$name")

    fun serviceJson(): File = File(home(), ".config/opencode/service.json")

    fun openCodeConfig(): File = File(home(), ".config/opencode/opencode.json")
}
