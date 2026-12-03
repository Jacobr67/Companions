package companions;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import edenmod.api.ModApi;

import java.io.File;

/**
 * Companion sounds from the mod folder (sounds/*.ogg, synthesized by sound/gen_sounds.py - no recordings or samples),
 * played with libGDX directly: volume falls off with distance and the pan follows the camera. Follows the game's own
 * sound switch and volume.
 */
final class Sounds {
    private Sounds() {}

    private static Sound bark, bark2, whine, whistle;
    private static boolean loaded;
    private static int played;

    private static Sound load(String name) {
        try {
            File dir = ModApi.modFolder(CompanionsMod.ID);
            File f = dir == null ? null : new File(dir, "sounds/" + name);
            if (f != null && f.isFile() && Gdx.audio != null) return Gdx.audio.newSound(Gdx.files.absolute(f.getAbsolutePath()));
            ModApi.warn(CompanionsMod.ID, "sound " + name + " not found (" + f + ")");
        } catch (Throwable t) {
            ModApi.warn(CompanionsMod.ID, "could not load sound " + name + ": " + t);
        }
        return null;
    }

    private static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        bark = load("hound-bark-1.ogg");
        bark2 = load("hound-bark-2.ogg");
        whine = load("hound-whine.ogg");
        whistle = load("whistle.ogg");
    }

    static String status() {
        ensureLoaded();
        int n = 0;
        for (Sound s : new Sound[]{bark, bark2, whine, whistle}) if (s != null) n++;
        return n + "/4 sounds loaded";
    }

    static boolean on() { return Config.sounds && GameBridge.soundOn(); }

    /** {volume, pan} of a sound at x,y,z, heard at the player's head */
    static float[] spatial(float x, float y, float z, float base, float range) {
        float[] h = GameBridge.playerHead();
        if (h == null) return null;
        float dx = x - h[0], dy = y - h[1], dz = z - h[2];
        float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float vol = base * Config.volume * GameBridge.soundVolume() * Math.max(0f, 1f - d / range);
        if (vol < 0.005f) return null;
        float pan = 0f;
        com.badlogic.gdx.graphics.PerspectiveCamera cam = GameBridge.camera();
        if (cam != null && d > 0.5f) {
            float rx = -cam.direction.z, rz = cam.direction.x, rl = (float) Math.hypot(rx, rz);
            if (rl > 1e-4f) pan = Math.max(-0.8f, Math.min(0.8f, (dx * rx + dz * rz) / (rl * Math.max(0.5f, (float) Math.hypot(dx, dz)))));
        }
        return new float[]{Math.min(1f, vol), pan};
    }

    private static void play(Sound s, Companion c, float base, float range, float pitch) {
        if (s == null || !on() || c == null) return;
        float[] sp = spatial(c.x, c.y + 0.5f, c.z, base, range);
        if (sp == null) return;
        try { s.play(sp[0], pitch, sp[1]); played++; } catch (Throwable ignored) {}
    }

    static void whistle() {
        ensureLoaded();
        if (whistle == null || !on()) return;
        try { whistle.play(0.7f * Config.volume * GameBridge.soundVolume(), 1f, 0f); } catch (Throwable ignored) {}
    }

    static final Brain.Voice VOICE = new Brain.Voice() {
        public void bark(Companion c) { ensureLoaded(); play(Math.random() < 0.5 ? bark : bark2, c, 0.9f, 60f, 0.95f + (float) Math.random() * 0.1f); }
        public void whine(Companion c) { ensureLoaded(); play(whine, c, 0.7f, 35f, 1f); }
    };

    /** no looping sounds: nothing to stop (called on world changes) */
    static void stop() {}
}
