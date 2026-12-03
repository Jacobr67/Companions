package companions;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import edenmod.api.ModApi;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * The HUD font. libGDX's no-argument BitmapFont() looks for arial-15.fnt, which the game does not ship, so it
 * throws. This loads the mod's own font (fonts/hud.fnt + hud.png in the mod folder, else the copy inside the mod
 * jar), and only if that fails libGDX's lsans-15 from the game jar or the game's own UI font.
 * Never throws: null means "no text" (logged once). Call from the render thread (onFrameEnd).
 */
final class ModFont {
    private ModFont() {}

    private static BitmapFont font;
    private static boolean tried;
    static String source = "not loaded";

    static BitmapFont get(String modId) {
        if (tried) return font;
        tried = true;
        StringBuilder why = new StringBuilder();
        font = load(modId, why);
        if (font != null) {
            try {
                font.getRegion().getTexture().setFilter(com.badlogic.gdx.graphics.Texture$TextureFilter.Linear, com.badlogic.gdx.graphics.Texture$TextureFilter.Linear);
                font.setUseIntegerPositions(false);
                font.getData().markupEnabled = false;
            } catch (Throwable ignored) {}
            ModApi.log(modId, "HUD font: " + source);
        } else {
            ModApi.warn(modId, "no HUD font could be loaded, text readouts are hidden (" + why + ")");
        }
        return font;
    }

    private static BitmapFont load(String modId, StringBuilder why) {
        try {                                                         // 1. the mod folder
            File dir = ModApi.modFolder(modId);
            File fnt = dir == null ? null : new File(dir, "fonts/hud.fnt"), png = dir == null ? null : new File(dir, "fonts/hud.png");
            if (fnt != null && fnt.isFile() && png.isFile()) {
                BitmapFont f = open(Gdx.files.absolute(fnt.getAbsolutePath()), Gdx.files.absolute(png.getAbsolutePath()));
                source = fnt.getAbsolutePath();
                return f;
            }
            why.append("no fonts/hud.fnt in the mod folder; ");
        } catch (Throwable t) { why.append("mod folder font: ").append(t).append("; "); }
        try {                                                         // 2. the copy inside the mod jar
            File tmp = new File(System.getProperty("java.io.tmpdir"), "edenmods-font-" + modId);
            if (!tmp.isDirectory() && !tmp.mkdirs()) throw new java.io.IOException("cannot create " + tmp);
            File fnt = new File(tmp, "hud.fnt"), png = new File(tmp, "hud.png");
            copy("/edenmods-font/hud.fnt", fnt);
            copy("/edenmods-font/hud.png", png);
            BitmapFont f = open(Gdx.files.absolute(fnt.getAbsolutePath()), Gdx.files.absolute(png.getAbsolutePath()));
            source = "mod jar (" + tmp + ")";
            return f;
        } catch (Throwable t) { why.append("jar font: ").append(t).append("; "); }
        try {                                                         // 3. libGDX's small font that the game jar has
            BitmapFont f = open(Gdx.files.classpath("com/badlogic/gdx/utils/lsans-15.fnt"), Gdx.files.classpath("com/badlogic/gdx/utils/lsans-15.png"));
            source = "libGDX lsans-15 (game jar)";
            return f;
        } catch (Throwable t) { why.append("lsans-15: ").append(t).append("; "); }
        try {                                                         // 4. the game's own UI font
            BitmapFont f = new BitmapFont((FileHandle) null, (FileHandle) null, false);
            if (f.getData() == null) throw new IllegalStateException("no data");
            source = "the game's UI font";
            return f;
        } catch (Throwable t) { why.append("game font: ").append(t); }
        return null;
    }

    /** the real 4-argument constructor (font file, image file, flip, integer positions) */
    private static BitmapFont open(FileHandle fnt, FileHandle png) { return new BitmapFont(fnt, png, false, false); }

    private static void copy(String res, File to) throws Exception {
        try (InputStream in = ModFont.class.getResourceAsStream(res)) {
            if (in == null) throw new java.io.FileNotFoundException(res + " not in the mod jar");
            Files.copy(in, to.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
