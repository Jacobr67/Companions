package companions;

/** What the companion logic needs to know about the world. The game implementation is GameBridge.GameEnv; tests use a fake. */
interface Env {
    /** top surface (terrain or blocks) at x,z searching down from yFrom; NaN when unknown (area not loaded) */
    float ground(float x, float z, float yFrom);
    /** visible water surface height */
    float water();
    /** 1 = full day, 0 = night */
    float daylight();
    float px();
    float py();
    float pz();
    /** horizontal view direction (need not be normalised) */
    float camX();
    float camZ();
    /** the player sits in a vehicle or seat */
    boolean riding();
}
