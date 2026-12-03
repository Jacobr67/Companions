package companions;

/** A placed Companion House, as last seen through the game's piece updates. */
final class House {
    final long id;
    float x, y, z, heading;
    /** seconds since the game last updated it (it is gone when this grows while you are near) */
    float unseen;

    House(long id, float x, float y, float z, float heading) { this.id = id; set(x, y, z, heading); }

    void set(float x, float y, float z, float heading) { this.x = x; this.y = y; this.z = z; this.heading = heading; unseen = 0f; }

    /** a point in house space (+Z = the door side) to world space */
    float wx(float lx, float lz) { return x + lx * (float) Math.cos(heading) + lz * (float) Math.sin(heading); }
    float wz(float lx, float lz) { return z - lx * (float) Math.sin(heading) + lz * (float) Math.cos(heading); }

    /** where the hound lies: in the doorway, looking out */
    float bedX() { return wx(0f, 0.35f); }
    float bedZ() { return wz(0f, 0.35f); }
    float bedY() { return y + 0.10f; }
}
