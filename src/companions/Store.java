package companions;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Properties;

/**
 * Remembers your companions per world in companions-worlds.properties in the mod folder (names, on/off, orders,
 * where they stay, the house they live in). Keyed by the world's save folder name. Nothing is written into the
 * world's own save.
 */
final class Store {
    final File file;
    final Properties p = new Properties();

    Store(File file) { this.file = file; load(); }

    void load() {
        p.clear();
        if (file == null || !file.isFile()) return;
        try (InputStream in = new FileInputStream(file)) { p.load(in); } catch (Exception ignored) {}
    }

    /** a key safe for a properties file, readable */
    static String worldKey(String saveName) {
        String s = saveName == null ? "default" : saveName;
        StringBuilder b = new StringBuilder();
        for (char ch : s.toCharArray()) b.append(Character.isLetterOrDigit(ch) || ch == '-' || ch == '_' ? ch : '_');
        return b.toString() + "." + Integer.toHexString(s.hashCode());
    }

    boolean known(String world) { return p.getProperty(world + ".hound.enabled") != null; }

    void read(String world, Companion c) {
        String k = world + ".hound.";              // keys of the Scout Drone from 1.0.0 (".drone.") are ignored
        c.enabled = Config.bool(p, k + "enabled", c.enabled);
        c.name = Config.name(p.getProperty(k + "name"), c.name);
        String m = p.getProperty(k + "mode", "follow");
        c.mode = m.equals("stay") ? Companion.STAY : m.equals("home") ? Companion.HOME : Companion.FOLLOW;
        c.stayX = f(k + "stayX"); c.stayY = f(k + "stayY"); c.stayZ = f(k + "stayZ");
        c.houseId = l(k + "house");
        c.houseX = f(k + "houseX"); c.houseY = f(k + "houseY"); c.houseZ = f(k + "houseZ"); c.houseHeading = f(k + "houseHeading");
        c.haveHouse = c.houseId != 0L;
        if (c.mode == Companion.HOME && !c.haveHouse) c.mode = Companion.FOLLOW;
        if (Float.isNaN(c.stayX + c.stayY + c.stayZ) && c.mode == Companion.STAY) c.mode = Companion.FOLLOW;
    }

    void write(String world, Companion c) {
        String k = world + ".hound.";
        p.setProperty(k + "enabled", Boolean.toString(c.enabled));
        p.setProperty(k + "name", c.name);
        p.setProperty(k + "mode", Companion.MODE[c.mode]);
        p.setProperty(k + "stayX", Float.toString(c.stayX)); p.setProperty(k + "stayY", Float.toString(c.stayY)); p.setProperty(k + "stayZ", Float.toString(c.stayZ));
        p.setProperty(k + "house", Long.toString(c.haveHouse ? c.houseId : 0L));
        p.setProperty(k + "houseX", Float.toString(c.houseX)); p.setProperty(k + "houseY", Float.toString(c.houseY));
        p.setProperty(k + "houseZ", Float.toString(c.houseZ)); p.setProperty(k + "houseHeading", Float.toString(c.houseHeading));
    }

    /** written to a temporary file first, then moved over the old one */
    boolean save() {
        if (file == null) return false;
        File tmp = new File(file.getPath() + ".tmp");
        try (OutputStream out = new FileOutputStream(tmp)) { p.store(out, "Companions: your companions in each world (written by the mod)"); }
        catch (Exception e) { return false; }
        if (file.exists() && !file.delete()) return tmp.renameTo(file);
        return tmp.renameTo(file);
    }

    private float f(String k) { try { return Float.parseFloat(p.getProperty(k, "NaN")); } catch (Exception e) { return Float.NaN; } }
    private long l(String k) { try { return Long.parseLong(p.getProperty(k, "0")); } catch (Exception e) { return 0L; } }
}
