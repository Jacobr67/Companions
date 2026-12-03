package companions;

import com.badlogic.gdx.Gdx;
import edenmod.api.EdenMod;
import edenmod.api.ModApi;

import java.io.File;
import java.util.Locale;

/**
 * Companions: a Trail Hound that keeps you company, with its name above it, orders (follow, stay,
 * come, home), a whistle key and a buildable Companion House. Singleplayer. The companions are not saved as pieces:
 * the mod keeps their names and orders per world in its own file (companions-worlds.properties).
 * Uses loader API 3 (onFrameEnd for the names): Eden Mod Loader 0.8.0+.
 */
public final class CompanionsMod implements EdenMod {
    public static final String ID = "companions";
    static final String MIN_LOADER = "0.8.0";
    static final String HOUSE_FILE = "companions-house";

    static final Env ENV = new GameBridge.GameEnv();
    static int houndUid, houseUid;
    static Brain brain;
    static Store store;
    static String world;
    private static Object lastWorld;
    private static int errors;
    private static long lastFrame;
    private static float saveT;
    private static long lastUse;

    static final Brain.Pieces PIECES = new Brain.Pieces() {
        public boolean spawn(Companion c) {
            int uid = houndUid;
            c.piece = GameBridge.spawn(uid, c);
            c.pieceUid = uid;
            return c.piece != null;
        }
        public void remove(Companion c) { GameBridge.remove(c.piece); c.piece = null; }
        public boolean alive(Companion c) { return GameBridge.alive(c.piece); }
    };

    public CompanionsMod() { ModApi.log(ID, "Companions loaded (loader " + ModApi.loaderVersion() + ")"); }

    @Override
    public void onDescriptorsLoaded() {
        Config.load();
        houndUid = uid("companions-hound");
        houseUid = uid(HOUSE_FILE);
        File dir = ModApi.modFolder(ID);
        store = new Store(new File(dir == null ? new File(".") : dir, "companions-worlds.properties"));
        if (versionNumber(ModApi.loaderVersion()) < versionNumber(MIN_LOADER))
            ModApi.warn(ID, "needs Eden Mod Loader " + MIN_LOADER + " or newer (this is " + ModApi.loaderVersion() + "): no names above companions");
    }

    private static int uid(String file) {
        Integer u = ModApi.descriptorUid(ID, file);
        if (u == null) ModApi.warn(ID, file + " was not added by the loader");
        return u == null ? 0 : u;
    }

    static boolean ready() { return houndUid != 0; }

    static boolean photoMode() { return "1".equals(System.getProperty("edenmods.photomode.active")); }

    private static boolean gameHasInput() { return Gdx.input != null && Gdx.input.isCursorCatched() && !GameBridge.typing(); }

    // ------------------------------------------------------------------ world changes and saving

    private static void enterWorld() {
        world = Store.worldKey(GameBridge.saveName());
        brain = new Brain(System.nanoTime(), Config.houndName);
        if (store != null && store.known(world)) {
            store.read(world, brain.hound);
        } else {
            brain.hound.enabled = Config.hound;
            brain.dirty = true;
            if (Config.hound) welcome = 4f;
        }
    }

    private static float welcome;

    static void save() {
        if (brain == null || store == null || world == null) return;
        store.write(world, brain.hound);
        if (!store.save()) ModApi.warn(ID, "could not write " + store.file);
        brain.dirty = false;
    }

    private static void leaveWorld() {
        if (brain != null && brain.dirty) save();
        if (brain != null) brain.hound.piece = null;
        Sounds.stop();
        GameBridge.forgetAll();
        brain = null; world = null;
    }

    private static void hideAll() {
        if (brain == null) return;
        for (Companion c : new Companion[]{brain.hound}) {
            if (c.piece != null) PIECES.remove(c);
            if (c.mode == Companion.FOLLOW) c.placed = false;
        }
        Sounds.stop();
    }

    // ------------------------------------------------------------------ hooks

    @Override
    public void onFrame() {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 0f : Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        try {
            Object w = GameBridge.world();
            if (w != lastWorld) { leaveWorld(); lastWorld = w; }
            if (!GameBridge.inWorld() || !GameBridge.companionWorld() || !ready()) return;
            if (brain == null) enterWorld();
            if (!ModApi.isOn(ID)) { hideAll(); return; }
            if (dt <= 0f) return;
            if (welcome > 0f && (welcome -= dt) <= 0f) {
                String m = brain.hound.name + " the Trail Hound joined you. Type /pet for orders.";
                if (brain.hound.enabled) GameBridge.say("Companions: " + m);
            }
            if (gameHasInput() && !photoMode()) {
                if (Config.keyWhistle >= 0 && Gdx.input.isKeyJustPressed(Config.keyWhistle)) whistle();
                if (Config.keyStay >= 0 && Gdx.input.isKeyJustPressed(Config.keyStay)) toggleStay();
            }
            GameBridge.ageHouses(dt, ENV.px(), ENV.pz());
            brain.update(ENV, GameBridge.HOUSES, PIECES, Sounds.VOICE, dt);
            for (Companion c : new Companion[]{brain.hound}) if (c.piece != null) GameBridge.sync(c.piece, c);
            saveT += dt;
            if (brain.dirty && saveT > 1f) { save(); saveT = 0f; }
        } catch (Throwable t) { if (errors++ < 10) ModApi.error(ID, "frame", t); }
    }

    @Override
    public void onFrameEnd() {
        try {
            if (brain == null || !GameBridge.inWorld() || !ModApi.isOn(ID) || photoMode()) return;
            Hud.draw(brain, Math.min(0.1f, Gdx.graphics.getDeltaTime()));
        } catch (Throwable t) { if (errors++ < 10) ModApi.error(ID, "draw", t); }
    }

    @Override
    public void onPieceMatrix(int behaviourId, Object behaviour, Object part, Object matrix) {
        if (behaviourId != ModApi.BEHAVIOUR_ELEVATOR || GameBridge.BY_PIECE.isEmpty()) return;
        try { GameBridge.matrix(part, matrix); } catch (Throwable ignored) {}
    }

    @Override
    public void onPieceUpdate(int behaviourId, Object behaviour, Object part) {
        if (behaviourId != ModApi.BEHAVIOUR_ELEVATOR) return;
        try { GameBridge.afterUpdate(part, houseUid); } catch (Throwable t) { if (errors++ < 10) ModApi.error(ID, "update", t); }
    }

    /** the companions themselves are not usable; using a Companion House sends them home or calls them back */
    @Override
    public boolean onPieceUse(int behaviourId, Object behaviour, Object part, Object user) {
        if (behaviourId != ModApi.BEHAVIOUR_ELEVATOR) return false;
        if (GameBridge.ours(part)) return true;
        try {
            House h = GameBridge.houseOf(part, houseUid);
            if (h == null) return false;
            long now = System.nanoTime();                           // one use reaches us for the server and the client copy
            if (now - lastUse < 350_000_000L) return true;
            lastUse = now;
            if (brain == null || !ModApi.isOn(ID)) { GameBridge.say("Companions is switched off in the mod menu (F8 or /mods)"); return true; }
            useHouse(h);
        } catch (Throwable t) { ModApi.error(ID, "use", t); }
        return true;
    }

    static void useHouse(House h) {
        Companion a = brain.hound;
        if (!a.enabled) { tell(a.name + " is dismissed. Type /pet summon."); return; }
        if (a.mode == Companion.HOME && a.houseId == h.id) {
            brain.come(a); Sounds.VOICE.bark(a);
            tell(names() + " coming with you");
        } else {
            brain.home(a, h);
            tell(names() + " going home");
        }
    }

    static String names() {
        return brain.hound.name + " is";
    }

    static void tell(String m) {
        Hud.toast(m);
        if (Config.chatMessages) GameBridge.say("Companions: " + m);
    }

    static void whistle() {
        Sounds.whistle();
        boolean any = false;
        for (Companion c : new Companion[]{brain.hound}) {
            if (!c.enabled) continue;
            brain.come(c);
            any = true;
        }
        if (brain.hound.enabled) Sounds.VOICE.bark(brain.hound);
        Hud.toast(any ? names() + " coming" : brain.hound.name + " is dismissed (/pet summon)");
    }

    static void toggleStay() {
        boolean allStay = true;
        for (Companion c : new Companion[]{brain.hound}) if (c.enabled && c.mode != Companion.STAY) allStay = false;
        for (Companion c : new Companion[]{brain.hound}) {
            if (!c.enabled) continue;
            if (allStay) brain.order(c, Companion.FOLLOW, ENV); else brain.order(c, Companion.STAY, ENV);
        }
        Hud.toast(names() + (allStay ? " following you" : " staying here"));
    }

    // ------------------------------------------------------------------ chat

    @Override
    public boolean onChatCommand(String cmd) {
        String raw = cmd.trim(), c = raw.toLowerCase(Locale.ROOT);
        String head = c.split("\\s+", 2)[0];
        if (!head.equals("pet") && !head.equals("companions") && !head.equals("companion")) return false;
        String arg = c.length() > head.length() ? c.substring(head.length()).trim() : "";
        String rawArg = raw.length() > head.length() ? raw.substring(head.length()).trim() : "";
        try {
            if (head.startsWith("companion") && arg.equals("reload")) {
                Config.load();
                tell("settings reloaded from " + Config.file().getName());
                return true;
            }
            if (!ready()) { GameBridge.say("Companions: the companion pieces were not added by the loader (see the loader log)"); return true; }
            if (!ModApi.isOn(ID)) { GameBridge.say("Companions is switched off in the mod menu (F8 or /mods)"); return true; }
            if (brain == null || !GameBridge.inWorld() || !GameBridge.companionWorld()) { GameBridge.say("Companions: load a saved world first"); return true; }
            Companion[] who = {brain.hound};
            String verb = arg.split("\\s+", 2)[0];
            switch (verb) {
                case "follow": for (Companion x : who) brain.order(x, Companion.FOLLOW, ENV); tell(label(who) + " following you"); break;
                case "stay": case "wait": case "sit": for (Companion x : who) brain.order(x, Companion.STAY, ENV); tell(label(who) + " staying here"); break;
                case "come": case "here": for (Companion x : who) brain.come(x); Sounds.VOICE.bark(brain.hound); tell(label(who) + " coming"); break;
                case "home": {
                    House h = Brain.nearest(GameBridge.HOUSES, ENV.px(), ENV.pz());
                    if (h == null) { tell("no Companion House nearby: build one (build menu, Companions), then use it or type /" + head + " home"); break; }
                    for (Companion x : who) brain.home(x, h);
                    tell(label(who) + " going home (" + Math.round(Math.hypot(h.x - ENV.px(), h.z - ENV.pz())) + " m away)");
                    break;
                }
                case "name": {
                    String n = rawArg.length() > 4 ? Config.name(rawArg.substring(4).trim(), "") : "";
                    if (n.isEmpty()) { GameBridge.say("Companions: /" + head + " name <name> (letters, digits, spaces; up to 20)"); break; }
                    String old = who[0].name; who[0].name = n; brain.dirty = true;
                    tell(old + " is now called " + n);
                    break;
                }
                case "dismiss": case "away": for (Companion x : who) brain.dismiss(x, PIECES); tell(label(who) + " dismissed (/" + head + " summon brings it back)"); break;
                case "summon": for (Companion x : who) { x.placed = false; brain.come(x); } tell(label(who) + " back with you"); break;
                default: status(head);
            }
        } catch (Throwable t) { GameBridge.say("Companions: " + t); }
        return true;
    }

    private static String label(Companion[] who) {
        return who[0].name;
    }

    private static void status(String head) {
        StringBuilder b = new StringBuilder("Companions: ");
        for (Companion c : new Companion[]{brain.hound}) {
            b.append(c.name).append(" the ").append(c.what()).append(": ");
            if (!c.enabled) b.append("dismissed");
            else {
                b.append(c.hurry ? "coming" : Companion.MODE[c.mode]);
                if (c.piece != null) b.append(", ").append(Math.round(c.dist(ENV.px(), ENV.pz()))).append(" m away");
                else if (c.mode != Companion.FOLLOW) b.append(", out of sight");
            }
            b.append(". ");
        }
        b.append(GameBridge.HOUSES.size()).append(" house(s) seen, ").append(Sounds.status()).append(". ");
        b.append("Orders: /").append(head.startsWith("companion") ? "pet or /companions" : head)
         .append(" follow | stay | come | home | name <name> | dismiss | summon")
         .append("; whistle key: ").append(keyName(Config.keyWhistle));
        GameBridge.say(b.toString());
        if (!ModApi.hookReady("pieceMatrix")) GameBridge.say("Companions: loader hook 'pieceMatrix' missing: companions cannot move their legs and rotors");
        if (!ModApi.hookReady("frameEnd")) GameBridge.say("Companions: loader hook 'frameEnd' missing (needs loader " + MIN_LOADER + "+): no names above them");
    }

    private static String keyName(int k) {
        if (k < 0) return "none";
        try { return com.badlogic.gdx.Input$Keys.toString(k); } catch (Throwable t) { return "" + k; }
    }

    static int versionNumber(String v) {
        try {
            String[] p = v.split("\\.");
            int n = 0;
            for (int i = 0; i < 3; i++) n = n * 100 + (i < p.length ? Integer.parseInt(p[i].replaceAll("\\D.*", "")) : 0);
            return n;
        } catch (Exception e) { return 0; }
    }
}
