package com.termux.agent;

/**
 * Result of running a command in the AgentTerm runtime.
 */
public final class CommandResult {

    public final String output;
    public final int exitCode;
    public final boolean timedOut;

    public CommandResult(String output, int exitCode, boolean timedOut) {
        this.output = output;
        this.exitCode = exitCode;
        this.timedOut = timedOut;
    }

    public boolean ok() {
        return !timedOut && exitCode == 0;
    }
}
