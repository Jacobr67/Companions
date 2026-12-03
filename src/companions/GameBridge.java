package companions;

import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * ALL use of the game's own (obfuscated) classes in one place. Names are for game build be41d0ea... and are
 * re-checked offline by tools/CheckRefs.java at build time.
 *
 * The hound is a placed-piece entity (d.c, ClassId 0) made from this mod's descriptors, created in code
 * the way the game creates its own fixed world pieces (world/r.java), but NOT persistent: the world never saves them
 * (the mod keeps their orders in its own file, see Store).
 *   d.c  .a(descriptor, pos, pos, 0, world, id, 0, 0, angle, persistent, 0, 0, null)  set up + entityManager.manage
 *        .ak position  .at facing (x, 0, z)  .ac pitch in degrees (+ = nose down)  .aZ removed  .A id  .dB main part
 *        .dr descriptor (.uid)  .aA its world  .dL draw offset (the Elevator behaviour moves it between floors on
 *        building lots: kept at 0)
 *   e.a  sub-part (a_K here, the build tool renames it): .a its piece  .h AssembledPart (.partUid .offsetX .offsetZ)
 *   world.ae  .entityManager (c.bf: .manage .getEntity)  .isPersistent  .getHauteurAt(x, yFrom, z) (whole metres)
 *             .island.generator (world.c.n: .a coarse / .d smooth land height)
 *   u.fT world  u.Z player (c.x; .f_() vehicle or seat)  u.fU save folder name  u.fH daylight  u.F floating origin
 *   l.e camera  l.G HUD shown  l.aE chat line open  aj.A / aj.a sound on / volume
 * Every part uses the game's Elevator behaviour (35): the loader's onPieceMatrix hook moves legs, head and tail,
 * onPieceUpdate finds placed Companion Houses, onPieceUse handles using one.
 */
final class GameBridge {
    private GameBridge() {}

    static final int HN_BODY = "HnBody FBX".hashCode(), HN_HEAD = "HnHead FBX".hashCode(), HN_LEG = "HnLeg FBX".hashCode(), HN_TAIL = "HnTail FBX".hashCode();
    /** hound joints (model space), as in models/gen_models.py */
    static final float REAR_HIP_Y = 0.48f, REAR_HIP_Z = -0.26f;

    private static final Vector3 X = new Vector3(1, 0, 0), Y = new Vector3(0, 1, 0), Z = new Vector3(0, 0, 1);
    static final Map<Object, Companion> BY_PIECE = new IdentityHashMap<>();
    /** placed Companion Houses by piece id */
    static final Map<Long, House> HOUSES = new HashMap<>();
    /** private id band (odd ids, well above the game's own even ones and apart from the Wildlife mod's band) */
    private static long nextId = 2_141_000_001L;

    static net.osaris.alchemist.world.ae world() { return net.osaris.alchemist.u.fT; }

    static boolean inWorld() {
        net.osaris.alchemist.c.x p = net.osaris.alchemist.u.Z;
        return world() != null && p != null && !p.aZ && net.osaris.alchemist.l.e != null;
    }

    /** companions only in normal saved worlds (not menus, tutorials or server-side copies) */
    static boolean companionWorld() {
        net.osaris.alchemist.world.ae w = world();
        return w != null && w.isPersistent && !(w instanceof net.osaris.alchemist.world.al) && w.entityManager != null;
    }

    /** the world's save folder name: the key for the mod's own save file */
    static String saveName() { String s = net.osaris.alchemist.u.fU; return s == null ? "default" : s; }

    // ------------------------------------------------------------------ pieces

    static Object spawn(int descriptorUid, Companion a) {
        net.osaris.alchemist.world.ae w = world();
        if (w == null || w.entityManager == null || descriptorUid == 0 || net.osaris.alchemist.d.g.b == null) return null;
        net.osaris.alchemist.descriptors.EventDescriptor d = net.osaris.alchemist.d.g.b.a(descriptorUid);
        if (d == null) return null;
        d.isPersistent = false;                                     // never saved with the world
        long id = freeId(w);
        if (id == 0L) return null;
        Vector3 pos = new Vector3(a.x, a.y, a.z);
        net.osaris.alchemist.d.c c = new net.osaris.alchemist.d.c();
        c.a(d, pos, new Vector3(pos), 0, w, id, 0L, 0, (float) Math.toDegrees(a.heading), false, 0L, 0L, null);
        w.entityManager.manage(c);                                  // as the game does for its own world pieces
        c.ad = 1f;
        c.ae = 1f;
        BY_PIECE.put(c, a);
        sync(c, a);
        return c;
    }

    private static long freeId(net.osaris.alchemist.world.ae w) {
        for (int i = 0; i < 64; i++) {
            long id = nextId;
            nextId += 2L;
            if (nextId > 2_146_000_000L) nextId = 2_141_000_001L;
            if (w.entityManager.getEntity(id) == null) return id;
        }
        return 0L;
    }

    static void remove(Object piece) {
        if (piece == null) return;
        BY_PIECE.remove(piece);
        ((net.osaris.alchemist.d.c) piece).aZ = true;               // the entity manager drops it
    }

    static boolean alive(Object piece) {
        if (piece == null) return false;
        net.osaris.alchemist.d.c c = (net.osaris.alchemist.d.c) piece;
        return !c.aZ && c.aA == world();
    }

    static void forgetAll() { BY_PIECE.clear(); HOUSES.clear(); }

    static void sync(Object piece, Companion a) {
        net.osaris.alchemist.d.c c = (net.osaris.alchemist.d.c) piece;
        c.ak.set(a.x, a.y, a.z);
        c.at.set((float) Math.sin(a.heading), 0f, (float) Math.cos(a.heading));
        c.ac = a.pitch;
        c.dL.setZero();
    }

    static net.osaris.alchemist.d.c pieceOf(Object part) {
        return part instanceof net.osaris.alchemist.e.a_K ? ((net.osaris.alchemist.e.a_K) part).a : null;
    }

    static boolean ours(Object part) {
        net.osaris.alchemist.d.c c = pieceOf(part);
        return c != null && BY_PIECE.containsKey(c);
    }

    static boolean isHouse(net.osaris.alchemist.d.c c, int houseUid) { return c != null && houseUid != 0 && c.dr != null && c.dr.uid == houseUid; }

    /** after the Elevator behaviour's update: keep the floor offset at zero; remember placed houses */
    static void afterUpdate(Object part, int houseUid) {
        net.osaris.alchemist.d.c c = pieceOf(part);
        if (c == null) return;
        if (BY_PIECE.containsKey(c)) { c.dL.setZero(); return; }
        if (!isHouse(c, houseUid)) return;
        if (c.dL != null) c.dL.setZero();
        if (c.aZ || c.A <= 0L || part != c.dB) return;          // (the game may update a server and a client copy: same id)
        float h = (float) Math.atan2(c.at.x, c.at.z);
        House hs = HOUSES.get(c.A);
        if (hs == null) HOUSES.put(c.A, new House(c.A, c.ak.x, c.ak.y, c.ak.z, h));
        else hs.set(c.ak.x, c.ak.y, c.ak.z, h);
    }

    /** forget houses the game stopped updating while you are near them (deconstructed) */
    static void ageHouses(float dt, float px, float pz) {
        HOUSES.values().removeIf(h -> (h.unseen += dt) > 4f && Math.hypot(h.x - px, h.z - pz) < 60f);
    }

    static House houseOf(Object part, int houseUid) {
        net.osaris.alchemist.d.c c = pieceOf(part);
        if (!isHouse(c, houseUid)) return null;
        House h = HOUSES.get(c.A);
        if (h == null) { h = new House(c.A, c.ak.x, c.ak.y, c.ak.z, (float) Math.atan2(c.at.x, c.at.z)); HOUSES.put(c.A, h); }
        return h;
    }

    // ------------------------------------------------------------------ pose (pieceMatrix hook, every frame, keep it cheap)

    static void matrix(Object partObj, Object matrixObj) {
        if (!(partObj instanceof net.osaris.alchemist.e.a_K) || !(matrixObj instanceof Matrix4)) return;
        net.osaris.alchemist.e.a_K part = (net.osaris.alchemist.e.a_K) partObj;
        if (part.a == null || part.h == null) return;
        Companion a = BY_PIECE.get(part.a);
        if (a == null) return;
        pose(a, part.h.partUid, part == part.a.dB, part.h.offsetX, part.h.offsetZ, (Matrix4) matrixObj);
    }

    /** the sub-part transform for one part (separate from the game types for the pose test) */
    static void pose(Companion a, int uid, boolean main, float ox, float oz, Matrix4 m) {
        {
            float sit = a.sit, lie = a.lie;
            if (main) {
                m.translate(0f, a.bob - 0.26f * sit - 0.30f * lie, 0f);
                if (sit > 0.001f) {                                     // sitting: the body tips up around the rear hips
                    m.translate(0f, REAR_HIP_Y, REAR_HIP_Z).rotate(X, -32f * sit).translate(0f, -REAR_HIP_Y, -REAR_HIP_Z);
                }
            } else if (uid == HN_HEAD) {
                m.rotate(Y, a.headYaw).rotate(X, a.headPitch + 20f * sit);
            } else if (uid == HN_LEG) {
                boolean front = oz > 0f, left = ox > 0f;
                float ph = a.legPhase + (front == left ? 0f : (float) Math.PI);
                float swing = (float) Math.sin(ph) * a.legAmp;
                float fold = front ? 32f * sit - 82f * lie : -28f * sit - 80f * lie;   // sitting: front legs upright, hind legs tucked forward
                m.rotate(X, swing + fold);
            } else if (uid == HN_TAIL) {
                float wag = (float) Math.sin(a.tailPhase) * (8f + 30f * a.tailWag);
                m.rotate(X, -10f * a.tailWag + 30f * lie).rotate(Y, wag);
            }
        }
    }

    // ------------------------------------------------------------------ the world, for Brain

    static final class GameEnv implements Env {
        public float ground(float x, float z, float yFrom) {
            net.osaris.alchemist.world.ae w = world();
            if (w == null) return Float.NaN;
            float g = w.getHauteurAt(x, yFrom, z);
            if (g == 1.0f || g == 0.0f) return Float.NaN;
            try {
                net.osaris.alchemist.world.c.n gen = w.island == null ? null : w.island.generator;
                if (gen != null && (float) gen.a(x, z, 1) == g) {
                    float fine = (float) gen.d(x, z, 1);
                    if (fine >= g - 1f && fine < g + 1f) return fine;
                }
            } catch (Throwable ignored) {}
            return g;
        }
        public float water() { return net.osaris.alchemist.world.g.hauteurEau() - 2f; }
        public float daylight() { return net.osaris.alchemist.u.fH; }
        public float px() { return net.osaris.alchemist.u.Z.ak.x; }
        public float py() { return net.osaris.alchemist.u.Z.ak.y; }
        public float pz() { return net.osaris.alchemist.u.Z.ak.z; }
        public float camX() { com.badlogic.gdx.graphics.PerspectiveCamera c = net.osaris.alchemist.l.e; return c == null ? 0f : c.direction.x; }
        public float camZ() { com.badlogic.gdx.graphics.PerspectiveCamera c = net.osaris.alchemist.l.e; return c == null ? 0f : c.direction.z; }
        public boolean riding() { try { return net.osaris.alchemist.u.Z.f_() != null; } catch (Throwable t) { return false; } }
    }

    // ------------------------------------------------------------------ misc

    static boolean soundOn() { return net.osaris.alchemist.aj.A; }
    static float soundVolume() { return net.osaris.alchemist.aj.a; }
    static com.badlogic.gdx.graphics.PerspectiveCamera camera() { return net.osaris.alchemist.l.e; }
    static Vector3 origin() { Vector3 f = net.osaris.alchemist.u.F; return f == null ? Vector3.Zero : f; }
    static boolean hud() { return net.osaris.alchemist.l.G; }
    static boolean typing() { return net.osaris.alchemist.l.aE; }
    static float[] playerHead() {
        net.osaris.alchemist.c.x p = net.osaris.alchemist.u.Z;
        return p == null ? null : new float[]{p.ak.x, p.ak.y + 1.6f, p.ak.z};
    }

    static void say(String msg) {
        try {
            net.osaris.alchemist.c.x p = net.osaris.alchemist.u.Z;
            if (p != null && p.bY != null) p.bY.message(msg); else net.osaris.alchemist.i.g.e(msg);
        } catch (Throwable ignored) {}
    }
}
