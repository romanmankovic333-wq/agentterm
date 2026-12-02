package com.termux.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class UiAuthTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void verifiesMatchingHeader() {
        UiAuth auth = new UiAuth("secret");
        assertTrue(auth.verify(auth.authHeader()));
        assertFalse(auth.verify("Basic " + android.util.Base64.encodeToString(
            "agentterm:wrong".getBytes(), android.util.Base64.NO_WRAP)));
        assertFalse(auth.verify(null));
    }

    @Test
    public void loadOrCreatePersistsPassword() throws Exception {
        File token = new File(folder.newFolder(".agentterm"), "ui-token");

        UiAuth first = UiAuth.loadOrCreate(token);
        UiAuth second = UiAuth.loadOrCreate(token);

        assertTrue(token.isFile());
        assertEquals(first.getPassword(), second.getPassword());
        assertEquals(64, first.getPassword().length());
        assertNotEquals("", first.getPassword());
    }
}
