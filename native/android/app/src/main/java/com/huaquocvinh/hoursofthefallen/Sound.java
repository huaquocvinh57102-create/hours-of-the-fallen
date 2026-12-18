package com.huaquocvinh.hoursofthefallen;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.SoundPool;

import java.util.HashMap;
import java.util.Map;

/**
 * The game's own music (assets/music) and sounds (assets/sfx), the same files the web game plays.
 * Which track and which sound to play is decided by the rules bundle (view.music, a reveal line's sfx);
 * this class only plays them. Music and sounds can each be turned off; the choice stays on the phone.
 */
final class Sound {
    private final Context ctx;
    private final SharedPreferences prefs;
    private final SoundPool pool;
    private final Map<String, Integer> ids = new HashMap<>();
    private MediaPlayer player;
    private String track;
    private boolean paused;

    Sound(Context c) {
        ctx = c.getApplicationContext();
        prefs = ctx.getSharedPreferences("hotf", Context.MODE_PRIVATE);
        pool = new SoundPool.Builder().setMaxStreams(6)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .build();
        try {
            String[] files = ctx.getAssets().list("sfx");
            if (files != null) for (String f : files) {
                if (!f.endsWith(".mp3")) continue;
                try (AssetFileDescriptor fd = ctx.getAssets().openFd("sfx/" + f)) { ids.put(f.substring(0, f.length() - 4), pool.load(fd, 1)); }
            }
        } catch (Exception ignored) { }
    }

    boolean musicOn() { return prefs.getBoolean("music", true); }
    boolean sfxOn() { return prefs.getBoolean("sfx", true); }
    void setMusicOn(boolean on) { prefs.edit().putBoolean("music", on).apply(); if (!on) stopMusic(); else { String t = track; track = null; music(t); } }
    void setSfxOn(boolean on) { prefs.edit().putBoolean("sfx", on).apply(); }

    /** A short sound by its file name in assets/sfx, without .mp3. Unknown names stay silent. */
    void play(String name) { play(name, 0.8f); }
    void play(String name, float vol) {
        if (!sfxOn() || name == null) return;
        Integer id = ids.get(name);
        if (id != null) pool.play(id, vol, vol, 1, 0, 1f);
    }

    /** Loops a track from assets/music ("title", "day", "night", "kings"); the same track keeps playing. */
    void music(String name) {
        if (name == null || name.equals(track) && player != null) { track = name; return; }
        track = name;
        stopMusic();
        if (!musicOn() || paused) return;
        try (AssetFileDescriptor fd = ctx.getAssets().openFd("music/" + name + ".mp3")) {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            mp.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            mp.setLooping(true);
            mp.setVolume(0.55f, 0.55f);
            mp.prepare();
            mp.start();
            player = mp;
        } catch (Exception e) { player = null; }
    }

    private void stopMusic() {
        if (player != null) { try { player.stop(); } catch (Exception ignored) { } player.release(); player = null; }
    }

    /** The app goes to the background: silence; back to the front: the same track again. */
    void pause() { paused = true; stopMusic(); }
    void resume() { paused = false; String t = track; track = null; music(t); }

    void release() { stopMusic(); pool.release(); }
}
