package companions;

import edenmod.api.ModApi;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.Properties;

/** companions.properties in the mod folder (defaults below are used for anything missing). */
final class Config {
    private Config() {}

    static boolean hound = true, names = true, sounds = true, chatMessages = true;
    static String houndName = "Scout";
    static int keyWhistle = 39, keyStay = -1;              // K; none
    static float volume = 0.8f, nameDistance = 25f, catchUp = 40f;

    static File file() { File d = ModApi.modFolder(CompanionsMod.ID); return new File(d == null ? new File(".") : d, "companions.properties"); }

    static void load() {
        Properties p = new Properties();
        File f = file();
        if (f.isFile()) {
            try (InputStream in = new FileInputStream(f)) { p.load(in); }
            catch (Exception e) { ModApi.warn(CompanionsMod.ID, "could not read " + f + ": " + e); }
        }
        apply(p);
    }

    static void apply(Properties p) {
        hound = bool(p, "houndForNewWorlds", true);
        houndName = name(p.getProperty("houndName"), "Scout");
        names = bool(p, "showNames", true);
        nameDistance = num(p, "nameDistance", 25f, 5f, 80f);
        sounds = bool(p, "sounds", true);
        volume = num(p, "soundVolume", 0.8f, 0f, 1f);
        chatMessages = bool(p, "chatMessages", true);
        catchUp = num(p, "houndCatchUpDistance", 40f, 15f, 100f);
        Integer k = key(p.getProperty("keyWhistle", "K"));
        keyWhistle = k == null ? 39 : k;
        Integer s = key(p.getProperty("keyStay", "none"));
        keyStay = s == null ? -1 : s;
    }

    /** names: letters, digits, spaces, - and ', at most 20 characters */
    static String name(String v, String def) {
        if (v == null) return def;
        String n = v.replaceAll("[^\\p{L}\\p{N} '\\-]", "").trim().replaceAll("\\s+", " ");
        if (n.length() > 20) n = n.substring(0, 20).trim();
        return n.isEmpty() ? def : n;
    }

    static Integer key(String name) {
        if (name == null) return null;
        String n = name.trim();
        if (n.isEmpty() || n.equalsIgnoreCase("none") || n.equalsIgnoreCase("off")) return null;
        try { return Integer.parseInt(n); }
        catch (Exception e) {
            try { int c = com.badlogic.gdx.Input$Keys.valueOf(n.length() == 1 ? n.toUpperCase(java.util.Locale.ROOT) : n); return c < 0 ? null : c; }
            catch (Throwable t) { return null; }
        }
    }

    static float num(Properties p, String k, float def, float lo, float hi) {
        try { float v = Float.parseFloat(p.getProperty(k, "" + def).trim()); return Float.isNaN(v) ? def : Math.max(lo, Math.min(hi, v)); }
        catch (Exception e) { return def; }
    }

    static boolean bool(Properties p, String k, boolean def) {
        String v = p.getProperty(k);
        return v == null ? def : v.trim().equalsIgnoreCase("true") || v.trim().equals("1") || v.trim().equalsIgnoreCase("yes");
    }
}
