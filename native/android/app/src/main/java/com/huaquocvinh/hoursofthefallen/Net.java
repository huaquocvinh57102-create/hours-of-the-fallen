package com.huaquocvinh.hoursofthefallen;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

/**
 * The line to the game's own online server (the same one the web game uses). The server holds the whole
 * match and sends each player only what they may see; this class wakes the server, opens the socket,
 * says hello (taking the seat back after a dropped line) and hands every message to the listener on
 * the main thread. Nothing about the player is stored on the server beyond the match itself.
 */
final class Net {
    static final String SERVER = "https://hours-of-the-fallen.onrender.com";

    interface Listener {
        void onMessage(JSONObject m);
        void onStatus(String status); // "waking", "open", "lost", "error"
    }

    private final OkHttpClient http = new OkHttpClient.Builder().pingInterval(25, TimeUnit.SECONDS).readTimeout(0, TimeUnit.MILLISECONDS).build();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Listener listener;
    private WebSocket ws;
    private boolean open, wanted;
    private String token = "", name = "", lang = "vi";
    private int retry;

    Net(Listener l) { listener = l; }

    boolean isOpen() { return open; }

    /** Wake the server (a free host sleeps when idle and takes up to a minute), then open the socket. */
    void connect(String playerName, String language) {
        name = playerName == null ? "" : playerName; lang = language; wanted = true;
        if (open) { hello(); return; }
        listener.onStatus("waking");
        new Thread(() -> {
            long t0 = System.currentTimeMillis();
            while (wanted) {
                try (Response r = http.newCall(new Request.Builder().url(SERVER + "/healthz").build()).execute()) {
                    if (r.isSuccessful() && r.body() != null && r.body().string().trim().equals("hotf-ok")) break;
                } catch (Exception ignored) { }
                if (System.currentTimeMillis() - t0 > 100_000) { main.post(() -> listener.onStatus("error")); return; }
                try { Thread.sleep(2500); } catch (InterruptedException e) { return; }
            }
            if (wanted) main.post(this::openSocket);
        }, "hotf-wake").start();
    }

    private void openSocket() {
        String url = SERVER.replaceFirst("^http", "ws") + "/ws";
        ws = http.newWebSocket(new Request.Builder().url(url).build(), new WebSocketListener() {
            @Override public void onOpen(WebSocket s, Response r) { main.post(() -> { if (s != ws) return; open = true; retry = 0; hello(); listener.onStatus("open"); }); }
            @Override public void onMessage(WebSocket s, String text) {
                main.post(() -> {
                    if (s != ws) return;
                    try {
                        JSONObject m = new JSONObject(text);
                        if ("welcome".equals(m.optString("t"))) token = m.optString("token", token);
                        listener.onMessage(m);
                    } catch (JSONException ignored) { }
                });
            }
            @Override public void onClosed(WebSocket s, int code, String reason) { main.post(() -> dropped(s)); }
            @Override public void onFailure(WebSocket s, Throwable t, Response r) { main.post(() -> dropped(s)); }
        });
    }

    private void dropped(WebSocket s) {
        if (s != ws) return;
        open = false; ws = null;
        if (!wanted) return;
        listener.onStatus("lost");
        // try to take the seat back: the server keeps it a while for a player whose line dropped
        main.postDelayed(() -> { if (wanted && !open) openSocket(); }, Math.min(5000, 1000 + 1000L * retry++));
    }

    private void hello() {
        JSONObject m = new JSONObject();
        try { m.put("t", "hello"); m.put("name", name); m.put("token", token); m.put("lang", lang); } catch (JSONException ignored) { }
        send(m);
    }

    void send(JSONObject m) { if (ws != null && open) ws.send(m.toString()); }

    void send(String type) {
        JSONObject m = new JSONObject();
        try { m.put("t", type); } catch (JSONException ignored) { }
        send(m);
    }

    /** Leave online play: tell the server (it ends any match as a surrender) and close the line. */
    void close() {
        wanted = false;
        if (ws != null) { send("leave"); ws.close(1000, "bye"); }
        ws = null; open = false;
    }
}
