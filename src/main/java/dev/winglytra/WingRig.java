package dev.winglytra;

/**
 * Geometry of the Void Wings: individually placed, overlapping feather planes, each textured with one sprite from
 * the supplied atlas (UVs from uv_map.json). Pure math, no Minecraft classes, so the same code drives the in-game
 * model and the offline preview renderer.
 *
 * Space: the player's body, in model pixels. x+ = player's left, y+ = down, z+ = away from the back.
 * Each feather is a flat quad hanging DOWN from its pivot (quill at the top, tip at the bottom), then:
 *   xRot (applied first) tilts it out of the back plane (lift / flap),
 *   yRot twists it, zRot fans it outward (negative = toward +x for the left wing).
 * Results are for the LEFT wing; the right wing mirrors x, yRot and zRot.
 */
public final class WingRig {
    private WingRig() {}

    public static final int PRIMARY = 0, SECONDARY = 1, COVERT = 2, ROOT = 3;
    /** Atlas rectangles {x, y, w, h} from uv_map.json (atlas 128 x 128). */
    public static final int[][] SPRITES = {{2, 2, 12, 40}, {26, 2, 12, 29}, {50, 2, 10, 19}, {74, 2, 14, 18}};
    public static final int ATLAS_SIZE = 128;
    /** Atlas pixels per model pixel: 0.5 makes a primary 6 x 20 model pixels (about elytra length). */
    public static final float SCALE = 0.5f;

    private static final float DEG = (float) (Math.PI / 180);
    /** Wing hinge on the upper back (left wing). */
    public static final float HINGE_X = 1.2f, HINGE_Y = 1.0f, HINGE_Z = 3.0f;

    /**
     * @param sprite    which atlas sprite
     * @param t         position along the wing, 0 = next to the spine, 1 = wing tip
     * @param layer     stacking offset away from the back (higher = drawn over lower ones)
     * @param restFan   fan angle when folded (degrees)
     * @param fanGain   how much of the wing spread this feather follows
     * @param drop      pivot offset down from the arm line (coverts sit a little lower, roots higher)
     * @param showFrom  wing spread (degrees) at which this feather appears. 0 = always visible.
     *                  Folded wings show only a few feathers; the in-between ones fan in as the wing opens.
     */
    public record Feather(int sprite, float t, float layer, float restFan, float fanGain, float drop, float showFrom) {}

    /** Back to front: primaries behind secondaries, then coverts, then the purple roots on top. */
    public static final Feather[] FEATHERS = build();

    private static Feather[] build() {
        java.util.List<Feather> f = new java.util.ArrayList<>();
        // 5 primaries, outer ones furthest back. Folded: only the 1st, 3rd and 5th show.
        for (int k = 4; k >= 0; k--) {
            float t = 0.6f + 0.1f * k;
            f.add(new Feather(PRIMARY, t, 0.40f - 0.08f * k, 1 + 1.2f * k, 0.35f + 0.55f * t, 0, k % 2 == 0 ? 0 : 20));
        }
        // 4 secondaries over the primaries' bases, inner ones on top. Folded: 2 show.
        for (int k = 3; k >= 0; k--) {
            float t = 0.12f + 0.13f * k;
            f.add(new Feather(SECONDARY, t, 1.00f - 0.08f * k, 1 + 1.5f * k, 0.35f + 0.55f * t, 0.5f, k % 2 == 0 ? 0 : 16));
        }
        // 3 coverts across the middle. Folded: just the middle one.
        for (int k = 2; k >= 0; k--) {
            float t = 0.15f + 0.22f * k;
            f.add(new Feather(COVERT, t, 1.55f - 0.06f * k, 2 + 3 * k, 0.3f + 0.55f * t, 1.5f, k == 1 ? 0 : 14));
        }
        // 2 dark purple roots at the shoulder.
        for (int k = 1; k >= 0; k--) {
            float t = 0.08f + 0.3f * k;
            f.add(new Feather(ROOT, t, 2.00f - 0.10f * k, -3 + 10 * k, 0.15f, -2.2f, 0));
        }
        return f.toArray(new Feather[0]);
    }

    /** Whether feather i is drawn in this pose. */
    public static boolean visible(WingPose p, int i) {
        return visible(p, i, 1f);
    }

    /**
     * @param density how many in-between feathers to keep: 0 = all of them always ("full"), 1 = default,
     *                above 1 = they wait until the wing is opened further ("light").
     */
    public static boolean visible(WingPose p, int i, float density) {
        return p.spread >= FEATHERS[i].showFrom() * density * DEG;
    }

    public static float density(String id) {
        if ("full".equalsIgnoreCase(id)) return 0f;
        if ("light".equalsIgnoreCase(id)) return 2.2f;
        return 1f;
    }

    /**
     * Computes the LEFT wing transform for feather i:
     * out = {pivotX, pivotY, pivotZ, xRot, yRot, zRot}
     */
    public static void pose(WingPose p, int i, float[] out) {
        Feather f = FEATHERS[i];
        float t = f.t();

        // The "arm": feathers are rooted along a line from the hinge that swings outward and lengthens as the wing opens.
        float armAngle = 70 * DEG + p.spread * 0.28f;          // from the vertical, outward
        float armLen = 3.2f + p.spread * 4.2f;          // compact when folded, long when open
        float along = (f.sprite() == ROOT ? 0.5f : 1f) * t * armLen;
        // 0 = folded, 1 = fully open: the 3D shaping below grows as the wing opens.
        float open = Math.max(0f, Math.min(1f, p.spread / (90 * DEG)));
        boolean root = f.sprite() == ROOT;

        out[0] = HINGE_X + (float) Math.sin(armAngle) * along;
        out[1] = HINGE_Y + (float) Math.cos(armAngle) * along + f.drop();
        // Layers stacked with real depth, and the middle of the wing bowed outward (camber), so it isn't a flat sheet.
        out[2] = HINGE_Z + f.layer() + open * 1.6f * (float) Math.sin(Math.PI * t);

        // Fan: folded = nearly parallel, open = spread from ~40 deg (inner) to ~100 deg (outer).
        float fan = f.restFan() * DEG + p.spread * f.fanGain() + p.tipSpread * t;

        // Lift / flap: the whole wing surface rises; the outer feathers bend extra (tip follow-through).
        float bend = (float) Math.pow(t, 1.5);
        float lift = (f.sprite() == ROOT ? 0.6f : 1f) * p.lift + p.tipLift * bend;

        // Per-feather life: tiny independent breathing, ruffle shake-outs, and airflow flutter at speed.
        float phase = i * 1.7f;
        lift += (float) Math.sin(p.time * 0.09f + phase) * 0.6f * DEG;
        lift += (float) Math.sin(p.time * 2.2f + phase) * 6f * DEG * p.ruffle;
        fan += (float) Math.sin(p.time * 1.9f + phase * 0.7f) * 3f * DEG * p.ruffle;
        if (f.sprite() == PRIMARY || f.sprite() == SECONDARY)
            lift += (float) Math.sin(p.time * 1.6f + phase * 0.9f) * 2.5f * DEG * p.wind * t;

        // Arch: the inner wing rises off the shoulder more than the tip, like a real wing's curve.
        if (!root) lift += open * 16 * DEG * (1 - t);
        // Never let the inner feathers swing down into the body / arms.
        if (t < 0.55f) lift = Math.max(lift, 5 * DEG);

        // Shingling: every feather is turned a little about its own length, so neighbours overlap like roof tiles.
        // Seen edge-on this gives the wing visible thickness instead of a paper-thin line.
        float shingle = root ? 0 : (6 + 16 * open) * DEG;

        out[3] = lift;
        out[4] = p.twist * t + shingle;
        out[5] = -fan;
    }
}
