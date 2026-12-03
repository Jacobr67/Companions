package companions;

import java.util.Map;
import java.util.Random;

/**
 * How the Trail Hound behaves. Free of game classes so it can be tested offline with a fake world
 * (see tests/companions).
 *  follow  trots behind you on your left, sits when you stop and lies down after a while. Catches up when you get
 *          far ahead (runs, then comes round to you if it cannot get through). Waits while you ride a vehicle and
 *          jumps out with you.
 *  stay    waits where you told it (sitting), watching you.
 *  home    walks to its Companion House and lies in the doorway.
 *  come    (also the whistle key) hurries to you, then follows.
 */
final class Brain {
    /** creates / removes the companions' game pieces */
    interface Pieces {
        boolean spawn(Companion c);
        void remove(Companion c);
        /** false once the game dropped the piece (area unloaded, world closed) */
        boolean alive(Companion c);
    }
    /** sounds */
    interface Voice {
        void bark(Companion c);
        void whine(Companion c);
    }

    static final float TWO_PI = (float) (Math.PI * 2);
    static final float STEP_UP = 1.05f, STEP_DOWN = 1.6f;
    /** companions further than this from you are not shown (they keep their place and come back when you return) */
    static final float SHOW = 140f;

    final Companion hound;
    final Random rnd;
    float time, playerSpeed, playerVx, playerVz, lastPx, lastPz;
    boolean havePlayer, wasRiding;
    /** set when something changed that should be saved */
    boolean dirty;

    Brain(long seed, String houndName) {
        rnd = new Random(seed);
        hound = new Companion(Companion.HOUND, houndName);
    }

    float r(float lo, float hi) { return lo + rnd.nextFloat() * (hi - lo); }
    static boolean bad(float v) { return Float.isNaN(v) || Float.isInfinite(v); }
    static float approach(float v, float target, float rate, float dt) { return v + (target - v) * Math.min(1f, rate * dt); }
    static float wrap(float a) {
        while (a > Math.PI) a -= TWO_PI;
        while (a < -Math.PI) a += TWO_PI;
        return a;
    }
    static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }

    // ------------------------------------------------------------------ orders

    void order(Companion c, int mode, Env e) {
        c.enabled = true;
        c.hurry = false;
        if (mode == Companion.STAY) { c.stayX = c.x; c.stayY = c.y; c.stayZ = c.z; if (!c.placed) { c.stayX = e.px(); c.stayY = e.py(); c.stayZ = e.pz(); } }
        c.mode = mode;
        c.stuckT = 0f; c.idleT = 0f;
        dirty = true;
    }

    /** come to me now (chat, whistle, house) */
    void come(Companion c) {
        c.enabled = true;
        c.mode = Companion.FOLLOW;
        c.hurry = true;
        c.stuckT = 0f; c.idleT = 0f; c.sit = Math.min(c.sit, 0.5f); c.lie = 0f;
        dirty = true;
    }

    /** go home to this house; false when there is none */
    boolean home(Companion c, House h) {
        if (h == null) return false;
        c.enabled = true;
        c.mode = Companion.HOME; c.hurry = false;
        c.houseId = h.id; c.houseX = h.x; c.houseY = h.y; c.houseZ = h.z; c.houseHeading = h.heading; c.haveHouse = true;
        c.stuckT = 0f;
        dirty = true;
        return true;
    }

    void dismiss(Companion c, Pieces pieces) {
        c.enabled = false;
        if (c.piece != null) pieces.remove(c);
        c.placed = false;
        dirty = true;
    }

    /** nearest known house to x,z (null when none) */
    static House nearest(Map<Long, House> houses, float x, float z) {
        House best = null; float bd = Float.MAX_VALUE;
        for (House h : houses.values()) {
            float d = (float) Math.hypot(h.x - x, h.z - z);
            if (d < bd) { bd = d; best = h; }
        }
        return best;
    }

    // ------------------------------------------------------------------ main step

    void update(Env e, Map<Long, House> houses, Pieces pieces, Voice voice, float dt) {
        if (!(dt > 0f)) return;
        dt = Math.min(dt, 0.1f);
        time += dt;
        float px = e.px(), pz = e.pz();
        if (havePlayer) {
            float d = (float) Math.hypot(px - lastPx, pz - lastPz);
            float sp = d > 40f ? 0f : d / dt;
            playerSpeed += (sp - playerSpeed) * Math.min(1f, dt * 4f);
            float vx = d > 40f ? 0f : (px - lastPx) / dt, vz = d > 40f ? 0f : (pz - lastPz) / dt;
            playerVx += (vx - playerVx) * Math.min(1f, dt * 6f);
            playerVz += (vz - playerVz) * Math.min(1f, dt * 6f);
        }
        lastPx = px; lastPz = pz; havePlayer = true;
        boolean riding = e.riding();
        for (Companion c : new Companion[]{hound}) {
            if (c.piece != null && !pieces.alive(c)) { c.piece = null; }
            if (!c.enabled) continue;
            // the house it lives in: follow it when it moves, give up when it is gone
            if (c.mode == Companion.HOME) {
                House h = houses.get(c.houseId);
                if (h != null) { c.houseX = h.x; c.houseY = h.y; c.houseZ = h.z; c.houseHeading = h.heading; c.haveHouse = true; }
                else if (c.haveHouse && time > 10f && Math.hypot(c.houseX - px, c.houseZ - pz) < 40f) {
                    c.houseGoneT += dt;                             // you are close and the game no longer has it
                    if (c.houseGoneT > 5f) { c.mode = Companion.STAY; c.stayX = c.x; c.stayY = c.y; c.stayZ = c.z; c.haveHouse = false; dirty = true; }
                }
                if (h != null) c.houseGoneT = 0f;
            }
            boolean show = visible(c, e, riding);
            if (!show) {
                if (c.piece != null) pieces.remove(c);
                c.piece = null;
                if (c.mode == Companion.FOLLOW) c.placed = false;   // comes back at your side
                continue;
            }
            if (!c.placed) place(c, e);
            if (!c.placed) continue;                                // nowhere to put it yet (area not loaded)
            if (c.piece == null && !pieces.spawn(c)) { c.piece = null; continue; }
            houndStep(c, e, voice, dt);
        }
        wasRiding = riding;
    }

    boolean visible(Companion c, Env e, boolean riding) {
        float px = e.px(), pz = e.pz();
        if (c.mode == Companion.FOLLOW) return !riding;                    // the hound waits while you drive
        float ax = c.mode == Companion.STAY ? c.stayX : c.houseX, az = c.mode == Companion.STAY ? c.stayZ : c.houseZ;
        return Math.hypot(ax - px, az - pz) < SHOW;
    }

    // ------------------------------------------------------------------ placing (first time, after a vehicle, when far behind)

    /** your facing on the ground plane, radians */
    static float facing(Env e) {
        float cx = e.camX(), cz = e.camZ();
        return cx * cx + cz * cz < 1e-6f ? 0f : (float) Math.atan2(cx, cz);
    }

    void place(Companion c, Env e) {
        if (c.mode == Companion.STAY) { c.x = c.stayX; c.z = c.stayZ; c.y = c.stayY; settle(c, e); c.placed = true; c.heading = (float) Math.atan2(e.px() - c.x, e.pz() - c.z); return; }
        if (c.mode == Companion.HOME && c.haveHouse) {
            c.x = bedX(c); c.z = bedZ(c); c.y = c.houseY + 0.10f; c.lie = 1f;
            c.heading = c.houseHeading; c.placed = true;
            return;
        }
        float f = facing(e);
        for (int t = 0; t < 10; t++) {                              // beside / behind you, on dry ground
            float a = f + (float) Math.PI + (t == 0 ? 0.6f : r(-2.2f, 2.2f)), d = t == 0 ? 2.2f : r(1.5f, 3.5f);
            float x = e.px() + (float) Math.sin(a) * d, z = e.pz() + (float) Math.cos(a) * d;
            float g = e.ground(x, z, e.py() + 2f);
            if (bad(g) || g < e.water() + 0.25f || Math.abs(g - e.py()) > 1.6f) continue;
            c.x = x; c.z = z; c.y = g; c.heading = f; c.placed = true; c.sit = 0f; c.lie = 0f;
            c.stuckT = 0f; c.blockedT = 0f;
            return;
        }
    }

    private void settle(Companion c, Env e) {
        if (c.kind != Companion.HOUND) return;
        float g = e.ground(c.x, c.z, c.y + 1.5f);
        if (!bad(g) && Math.abs(g - c.y) < 3f) c.y = g;
    }

    float bedX(Companion c) { return c.houseX + 0.35f * (float) Math.sin(c.houseHeading); }
    float bedZ(Companion c) { return c.houseZ + 0.35f * (float) Math.cos(c.houseHeading); }

    // ------------------------------------------------------------------ Trail Hound

    static boolean walkable(Env e, float g, float y) {
        return !bad(g) && g > e.water() + 0.2f && g - y <= STEP_UP && y - g <= STEP_DOWN;
    }

    void houndStep(Companion c, Env e, Voice voice, float dt) {
        float px = e.px(), py = e.py(), pz = e.pz();
        float dPlayer = c.dist(px, pz);
        float tx, tz, want = 0f, arrive;
        boolean atHome = false;
        if (c.mode == Companion.FOLLOW) {
            // come out of the vehicle with you
            if (wasRiding && !e.riding()) { c.placed = false; place(c, e); }
            float f = facing(e);
            float sx = (float) Math.cos(f), sz = -(float) Math.sin(f);           // your left
            tx = px + sx * 1.1f - (float) Math.sin(f) * 1.6f;                  // slot: behind you on the left
            tz = pz + sz * 1.1f - (float) Math.cos(f) * 1.6f;
            if (c.hurry) { tx = px + sx * 1.2f + (float) Math.sin(f) * 0.6f; tz = pz + sz * 1.2f + (float) Math.cos(f) * 0.6f; }
            float dSlot = c.dist(tx, tz);
            arrive = c.hurry ? 0.6f : 0.9f;
            boolean go = dSlot > (c.speed > 0.3f ? arrive : 2.2f) && dPlayer > 1.0f;
            if (go) want = c.hurry || dPlayer > 12f ? 7.5f : dPlayer > 6f ? 4.2f : 1.7f;
            if (c.hurry && dPlayer < 2.2f) { c.hurry = false; c.tailWag = 1f; }
            // too far behind, or stuck where it cannot get through: comes round to you
            if (dPlayer > Config.catchUp || Math.abs(c.y - py) > 12f) { c.placed = false; place(c, e); return; }
        } else if (c.mode == Companion.STAY) {
            tx = c.stayX; tz = c.stayZ; arrive = 0.5f;
            if (c.dist(tx, tz) > arrive + 0.3f) want = 1.7f;
        } else {
            tx = bedX(c); tz = bedZ(c); arrive = 0.25f;
            float d = c.dist(tx, tz);
            if (d > 35f) { c.placed = false; place(c, e); return; }      // far away: it went home on its own
            if (d > arrive) want = d > 6f ? 4.2f : 1.4f;
            else atHome = true;
        }

        float desired = want > 0f ? (float) Math.atan2(tx - c.x, tz - c.z) : c.heading;
        if (c.blocked && want > 0f) {                                       // round the obstacle: slide along it
            if (c.slideDir == 0f) c.slideDir = rnd.nextBoolean() ? 1f : -1f;
            c.blockedT += dt;
            if (c.blockedT > 1.6f) { c.slideDir = -c.slideDir; c.blockedT = 0f; }
            desired += c.slideDir * 1.3f;
        } else if (!c.blocked) { c.blockedT = 0f; c.slideDir = 0f; }
        if (want > 0f) {
            float diff = wrap(desired - c.heading), maxTurn = (float) Math.toRadians(want > 3f ? 360f : 200f) * dt;
            c.heading = wrap(c.heading + clamp(diff, -maxTurn, maxTurn));
            if (Math.abs(diff) > 1.4f) want *= 0.35f;
        } else if (atHome) {
            c.heading = wrap(c.heading + clamp(wrap(c.houseHeading - c.heading), -2f * dt, 2f * dt));
        } else if (dPlayer < 25f) {                                         // idle: turn towards you now and then
            float look = (float) Math.atan2(px - c.x, pz - c.z), diff = wrap(look - c.heading);
            if (Math.abs(diff) > 1.3f) c.heading = wrap(c.heading + clamp(diff, -1.5f * dt, 1.5f * dt));
        }
        c.speed = approach(c.speed, want, want > c.speed ? 3f : 5f, dt);

        // move, keeping to walkable ground
        boolean moved = false;
        c.blocked = false;
        if (c.speed > 0.02f) {
            float sin = (float) Math.sin(c.heading), cos = (float) Math.cos(c.heading);
            float nx = c.x + sin * c.speed * dt, nz = c.z + cos * c.speed * dt;
            float lx = c.x + sin * 0.7f, lz = c.z + cos * 0.7f;
            float gn = e.ground(nx, nz, c.y + 1.5f), gl = e.ground(lx, lz, c.y + 1.5f), gh = e.ground(lx, lz, c.y + 8f);
            boolean tall = !bad(gh) && gh - c.y > STEP_UP;
            if (!tall && walkable(e, gn, c.y) && walkable(e, gl, c.y)) {
                c.x = nx; c.z = nz;
                c.y = Math.abs(gn - c.y) > 0.25f ? approach(c.y, gn, 12f, dt) : gn;
                moved = true;
            } else {
                c.blocked = true;
                c.speed *= 0.4f;
            }
        }
        if (atHome) c.y = approach(c.y, c.houseY + 0.10f, 8f, dt);
        else {
            float gy = e.ground(c.x, c.z, c.y + 1.5f);
            if (!bad(gy) && Math.abs(gy - c.y) < 2f) c.y = approach(c.y, gy, 10f, dt);
        }
        // no progress towards you for a while (a wall, a cliff, water): it comes round to you
        if (c.mode == Companion.FOLLOW && want > 0.1f && dPlayer > 5f) {
            if (dPlayer < c.bestD - 1f) { c.bestD = dPlayer; c.stuckT = 0f; }
            else if ((c.stuckT += dt) > 5f) { c.placed = false; place(c, e); c.stuckT = 0f; c.bestD = Float.MAX_VALUE; return; }
        } else { c.stuckT = 0f; c.bestD = dPlayer; }

        // pose: legs, head, tail; sit when you stop, lie down after a while (and at home)
        boolean still = c.speed < 0.15f;
        c.idleT = still ? c.idleT + dt : 0f;
        float sitWant = still && c.idleT > 1.5f && !atHome ? 1f : 0f;
        float lieWant = still && (atHome || c.idleT > 30f) ? 1f : 0f;
        c.lie = approach(c.lie, lieWant, 3f, dt);
        c.sit = approach(c.sit, lieWant > 0f ? 0f : sitWant, 4f, dt);
        float ampWant = c.speed < 0.05f ? 0f : Math.min(1f, c.speed / 1.5f) * (c.speed > 5f ? 42f : c.speed > 3f ? 34f : 26f);
        c.legAmp = approach(c.legAmp, ampWant, 6f, dt);
        float stride = c.speed > 5f ? 1.6f : c.speed > 3f ? 1.1f : 0.75f;
        c.legPhase = (c.legPhase + c.speed / stride * TWO_PI * dt) % TWO_PI;
        if (c.legAmp < 0.5f) c.legPhase = approach(c.legPhase, c.legPhase < Math.PI ? 0f : TWO_PI, 3f, dt);
        c.bob = Math.abs((float) Math.sin(c.legPhase)) * 0.035f * c.legAmp / 30f;
        c.pitch = approach(c.pitch, 0f, 4f, dt);
        // head: looks at you when close and still, down a little when running
        float headYawWant = 0f, headPitchWant = c.speed > 4f ? 8f : 0f;
        if (still && dPlayer < 15f) {
            float look = wrap((float) Math.atan2(px - c.x, pz - c.z) - c.heading);
            headYawWant = clamp((float) Math.toDegrees(look), -60f, 60f);
            float up = (float) Math.toDegrees(Math.atan2((py + 1.5f) - (c.y + 0.7f), Math.max(0.5f, dPlayer)));
            headPitchWant = clamp(-up, -35f, 20f) - (c.lie > 0.5f ? 10f : 0f);
        }
        c.headYaw = approach(c.headYaw, headYawWant, 4f, dt);
        c.headPitch = approach(c.headPitch, headPitchWant, 4f, dt);
        // tail: wags when you are near or just called it, hangs when it waits far from you
        float wagWant = c.hurry || dPlayer < 4f ? 1f : (c.mode == Companion.FOLLOW ? 0.35f : 0.1f);
        c.tailWag = approach(c.tailWag, wagWant, 2f, dt);
        c.tailPhase = (c.tailPhase + dt * (4f + 7f * c.tailWag)) % TWO_PI;

        c.barkT -= dt;
        if (c.mode == Companion.STAY && dPlayer > 25f && dPlayer < 60f && c.barkT <= 0f && rnd.nextFloat() < dt * 0.02f) {
            c.barkT = 40f; voice.whine(c);                                  // misses you
        }
    }
}
