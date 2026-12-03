package companions;

/** The Trail Hound: orders, position and pose (written to its game piece every frame). */
final class Companion {
    static final int HOUND = 0;
    static final int FOLLOW = 0, STAY = 1, HOME = 2;
    static final String[] MODE = {"follow", "stay", "home"};

    final int kind;
    String name;
    /** false = sent away (/pet dismiss): no piece until summoned */
    boolean enabled = true;
    int mode = FOLLOW;
    /** running to you after "come" or the whistle, until it is close */
    boolean hurry;
    /** where it stays (STAY), and the house it lives in (HOME) */
    float stayX, stayY, stayZ;
    long houseId;
    float houseX, houseY, houseZ, houseHeading;
    boolean haveHouse;
    float houseGoneT;

    /** position (feet), heading in radians (0 = +Z, PI/2 = +X), pitch (+ = nose down) */
    float x, y, z, heading, pitch;
    boolean placed;
    float speed, vx, vy, vz;
    float stuckT, idleT, blockedT, bestD = Float.MAX_VALUE;
    boolean blocked;
    float slideDir;

    float legPhase, legAmp, bob, headPitch, headYaw, tailWag, tailPhase, sit, lie;

    float barkT;
    /** the game piece (net.osaris.alchemist.d.c) or a test stand-in; null while hidden */
    Object piece;
    /** descriptor the piece was made from */
    int pieceUid;

    Companion(int kind, String name) { this.kind = kind; this.name = name; }

    String what() { return "Trail Hound"; }
    float dist(float px, float pz) { return (float) Math.hypot(x - px, z - pz); }
}
