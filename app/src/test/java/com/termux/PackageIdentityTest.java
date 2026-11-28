package com.termux;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import com.termux.shared.termux.TermuxConstants;

import org.junit.Test;

public class PackageIdentityTest {
    @Test
    public void packageNameEqualsApplicationId() {
        assertEquals(BuildConfig.APPLICATION_ID, TermuxConstants.TERMUX_PACKAGE_NAME);
    }

    @Test
    public void appNameIsAgentTerm() {
        assertEquals("AgentTerm", TermuxConstants.TERMUX_APP_NAME);
    }

    @Test
    public void packageNameIsNotUpstreamTermux() {
        assertFalse("com.termux".equals(TermuxConstants.TERMUX_PACKAGE_NAME));
    }
}