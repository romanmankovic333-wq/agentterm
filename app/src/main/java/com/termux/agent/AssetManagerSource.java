package com.termux.agent;

import android.content.Context;
import android.content.res.AssetManager;

import java.io.IOException;
import java.io.InputStream;

/**
 * Serves the web UI bundled in app/src/main/assets/ui.
 */
public class AssetManagerSource implements AssetSource {

    private static final String ROOT = "ui/";

    private final AssetManager assets;

    public AssetManagerSource(Context context) {
        this.assets = context.getAssets();
    }

    @Override
    public boolean exists(String path) throws IOException {
        try {
            assets.open(ROOT + path).close();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public InputStream open(String path) throws IOException {
        return assets.open(ROOT + path);
    }
}
