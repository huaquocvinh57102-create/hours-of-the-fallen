package com.huaquocvinh.hoursofthefallen;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.whl.quickjs.android.QuickJSLoader;
import com.whl.quickjs.wrapper.QuickJSContext;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The game's rules, run in QuickJS from assets/hotf-core.js (built from public/index.html).
 * One thread owns the JavaScript engine; every call goes through it, and the answer comes back on the
 * main thread. Calls are the ones in native/core/api.js: newMatch, view, swap, check, reveal, card, catalog.
 */
public final class GameCore {
    public interface Callback { void done(JSONObject result); }

    private static boolean loaded;
    // The computer opponent thinks deep (Expert): give the engine's thread a roomy stack.
    private final ExecutorService js = Executors.newSingleThreadExecutor(r -> new Thread(null, r, "hotf-js", 64L * 1024 * 1024));
    private final Handler main = new Handler(Looper.getMainLooper());
    private QuickJSContext ctx;

    public GameCore(Context app, String lang) {
        js.execute(() -> {
            if (!loaded) { QuickJSLoader.init(); loaded = true; }
            ctx = QuickJSContext.create();
            ctx.evaluate("globalThis.HOTF_LANG = " + JSONObject.quote(lang) + ";");
            ctx.evaluate(readAsset(app, "hotf-core.js"), "hotf-core.js");
        });
    }

    public void call(String name, JSONObject args, Callback cb) {
        final String a = args == null ? "{}" : args.toString();
        js.execute(() -> {
            JSONObject out;
            try {
                Object r = ctx.evaluate("HOTF.call(" + JSONObject.quote(name) + ", " + JSONObject.quote(a) + ")");
                out = new JSONObject(String.valueOf(r));
            } catch (Throwable e) {
                out = new JSONObject();
                try { out.put("error", String.valueOf(e)); } catch (JSONException ignored) { }
            }
            final JSONObject res = out;
            if (cb != null) main.post(() -> cb.done(res));
        });
    }

    public void close() {
        js.execute(() -> { if (ctx != null) { ctx.destroy(); ctx = null; } });
        js.shutdown();
    }

    static String readAsset(Context c, String path) {
        try (InputStream in = c.getAssets().open(path)) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] b = new byte[64 * 1024];
            int n;
            while ((n = in.read(b)) > 0) buf.write(b, 0, n);
            return buf.toString(StandardCharsets.UTF_8.name());
        } catch (IOException e) {
            throw new IllegalStateException("missing asset " + path, e);
        }
    }
}
