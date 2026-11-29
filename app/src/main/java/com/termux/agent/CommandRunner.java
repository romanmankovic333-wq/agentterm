package com.termux.agent;

/**
 * Runs a command inside the AgentTerm runtime.
 */
public interface CommandRunner {
    String run(String... cmd);
}
