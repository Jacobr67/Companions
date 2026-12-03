package companions;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector3;

/** The hound's name above it and short notices, drawn after the game's own HUD (loader hook onFrameEnd). */
final class Hud {
    private Hud() {}

    private static SpriteBatch batch;
    private static TextureRegion white;
    private static BitmapFont font;
    private static final GlyphLayout layout = new GlyphLayout();
    private static final Vector3 v = new Vector3(), tmp = new Vector3();
    private static String msg;
    private static float msgTime;

    static void toast(String m) { msg = m; msgTime = 2.5f; }

    /** false = nothing can be drawn this session (no font): logged once by ModFont */
    private static boolean ensure() {
        if (batch == null) {
            font = ModFont.get(CompanionsMod.ID);                  // never null-and-half-set: font first, then the batch
            if (font == null) return false;
            Pixmap p = new Pixmap(1, 1, com.badlogic.gdx.graphics.Pixmap$Format.RGBA8888);
            p.setColor(Color.WHITE); p.fill();
            white = new TextureRegion(new Texture(p)); p.dispose();
            batch = new SpriteBatch(200);
        }
        return font != null;
    }

    /** height of the name above the companion's position */
    static float tagHeight(Companion c) { return 1.15f - 0.15f * c.sit - 0.40f * c.lie; }

    static void draw(Brain b, float dt) {
        boolean names = Config.names && GameBridge.hud() && b != null;
        if (!names && msgTime <= 0f) return;
        PerspectiveCamera cam = GameBridge.camera();
        if (cam == null || !ensure()) return;
        int w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();
        if (w <= 0 || h <= 0) return;
        Gdx.gl.glViewport(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDisable(GL20.GL_CULL_FACE);
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        batch.getProjectionMatrix().setToOrtho2D(0, 0, w, h);
        float s = Math.max(0.8f, h / 1080f);
        batch.begin();
        batch.enableBlending();
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        if (names) {
            Vector3 org = GameBridge.origin();
            for (Companion c : new Companion[]{b.hound}) {
                if (c.piece == null || !c.enabled || c.name == null || c.name.isEmpty()) continue;
                v.set(c.x, c.y + tagHeight(c), c.z).add(org);       // render space = world + floating origin
                float d = tmp.set(v).sub(cam.position).len();
                if (d > Config.nameDistance || tmp.dot(cam.direction) < cam.near * 2f) continue;   // too far or behind you
                cam.project(v);
                float fade = Math.min(1f, (Config.nameDistance - d) / 5f);
                font.getData().setScale(s * 0.62f * Math.max(0.75f, Math.min(1.15f, 9f / Math.max(1f, d))));
                layout.setText(font, c.name);
                float x = v.x - layout.width / 2f, y = v.y + layout.height;
                batch.setColor(0.05f, 0.06f, 0.08f, 0.45f * fade);
                batch.draw(white, x - 5 * s, y - layout.height - 4 * s, layout.width + 10 * s, layout.height + 8 * s);
                font.setColor(1f, 0.93f, 0.80f, 0.95f * fade);
                font.draw(batch, c.name, x, y);
            }
        }
        if (msgTime > 0f && msg != null) {
            msgTime -= dt;
            font.getData().setScale(s * 0.70f);
            layout.setText(font, msg);
            float al = Math.min(1f, msgTime * 2f), x = (w - layout.width) / 2f, y = h * 0.22f;
            batch.setColor(0.05f, 0.06f, 0.08f, 0.55f * al);
            batch.draw(white, x - 12 * s, y - layout.height - 9 * s, layout.width + 24 * s, layout.height + 18 * s);
            font.setColor(1f, 1f, 1f, al);
            font.draw(batch, msg, x, y);
        }
        batch.setColor(Color.WHITE);
        batch.end();
    }

    static void dispose() {
        try { if (batch != null) batch.dispose(); if (white != null) white.getTexture().dispose(); } catch (Throwable ignored) {}
        batch = null; white = null;
    }
}
