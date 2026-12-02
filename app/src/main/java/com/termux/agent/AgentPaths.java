package com.termux.agent;

import com.termux.shared.termux.TermuxConstants;

import java.io.File;

/**
 * Paths of the AgentTerm runtime inside the app's private data directory.
 */
public final class AgentPaths {

    private AgentPaths() {}

    public static String prefix() {
        return TermuxConstants.TERMUX_PREFIX_DIR_PATH;
    }

    public static String home() {
        return TermuxConstants.TERMUX_HOME_DIR_PATH;
    }

    public static File bin(String name) {
        return new File(prefix(), "bin/" + name);
    }

    public static File serviceJson() {
        return new File(home(), ".config/opencode/service.json");
    }

    public static File uiToken() {
        return new File(home(), ".agentterm/ui-token");
    }

    public static File openCodeConfig() {
        return new File(home(), ".config/opencode/opencode.json");
    }
}
