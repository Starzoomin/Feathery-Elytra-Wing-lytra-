package dev.winglytra;

/**
 * One frame of wing pose. Angles in radians. Same for both wings (the right wing is mirrored).
 *
 * spread    - how far the wing fans out: 0 = folded down the back, ~PI/2 = fully open sideways.
 * lift      - tilt out of the back plane; positive moves the feathers away from your back (up, while gliding).
 *             Flapping is this angle going up and down.
 * twist     - feathering rotation, strongest at the outer feathers.
 * tipSpread / tipLift - extra fan and bend for the outer feathers (follow-through, curling).
 * time      - animation clock in ticks (for per-feather micro motion).
 * ruffle    - 0..1, how much the individual feathers are shaking out right now.
 * wind      - 0..1, airflow flutter on the outer feathers while flying fast.
 */
public final class WingPose {
    public float spread, lift, twist, tipSpread, tipLift;
    public float time, ruffle, wind;

    public void set(float spread, float lift, float twist, float tipSpread, float tipLift) {
        this.spread = spread;
        this.lift = lift;
        this.twist = twist;
        this.tipSpread = tipSpread;
        this.tipLift = tipLift;
    }
}
