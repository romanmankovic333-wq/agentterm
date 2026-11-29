package com.termux.agent;

import java.io.IOException;
import java.io.InputStream;

/**
 * Source of the static web UI files bundled in the APK assets.
 */
public interface AssetSource {
    boolean exists(String path) throws IOException;

    InputStream open(String path) throws IOException;
}
