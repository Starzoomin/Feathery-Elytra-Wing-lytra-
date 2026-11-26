package dev.winglytra;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Wing-Lytra's animation brain. Every client tick it picks target angles for the current activity
 * (idle, walking, sneaking, falling, gliding...) and moves the wing joints toward them with springs,
 * so the wings overshoot, settle and react instead of snapping between poses.
 * Rendering interpolates between ticks. See {@link WingPose} for what each angle means.
 */
public final class WingAnimator {
    private static final float DEG = Mth.DEG_TO_RAD;

    // Folded on the back: hanging almost straight down, a little V, tips held off the legs.
    private static final float REST_SPREAD = 6 * DEG, REST_LIFT = 12 * DEG, REST_TIP_LIFT = -5 * DEG;

    private final Spring spread = new Spring(REST_SPREAD);
    private final Spring lift = new Spring(REST_LIFT);
    private final Spring twist = new Spring(0);
    private final Spring tipSpread = new Spring(0);
    private final Spring tipLift = new Spring(REST_TIP_LIFT);

    private float flapPhase, flapAmount, lastSpeed, lastFallSpeed;
    private boolean wasGliding, wasOnGround = true;
    private float ruffleNow, windNow, ruffleOut, windOut;
    private int lastTick;

    private int ruffleCooldown = 160, ruffleTick = -1;
    private static final int RUFFLE_LENGTH = 16;
    private int stretchCooldown = 700, stretchTick = -1;
    private static final int STRETCH_LENGTH = 44;

    public void tick(Player p) {
        WingConfig cfg = WingConfig.get();
        float live = Math.max(0f, cfg.idleLiveliness);
        float flapCfg = Math.max(0f, cfg.flapStrength);
        float t = p.tickCount;

        Vec3 v = p.getDeltaMovement();
        float speed = (float) v.length();
        float accel = speed - lastSpeed;
        boolean gliding = p.isFallFlying();
        boolean onGround = p.onGround();

        ruffleNow = 0;
        float windTarget = 0;
        float tS, tL, tT = 0, tTS = 0, tTL = REST_TIP_LIFT;
        float stiff = 0.16f, damp = 0.72f;

        if (gliding) {
            // ================= FLYING =================
            float dive = 0f;
            if (speed > 1.0E-4f && v.y < 0) dive = (float) Math.pow(-v.y / speed, 1.5);
            // Level flight: wide open with a slight upward V. Steep dive: swept back toward the feet.
            tS = Mth.lerp(dive, 92 * DEG, 30 * DEG);
            tL = Mth.lerp(dive, 8 * DEG, 22 * DEG);
            tTS = Mth.lerp(dive, 4 * DEG, -6 * DEG);
            tTL = Mth.lerp(dive, 6 * DEG, 10 * DEG);

            // Soaring: slow rocking so the wings never look frozen.
            tL += Mth.sin(t * 0.12f) * 3 * DEG * (1 - dive);
            tT = Mth.sin(t * 0.12f + 0.8f) * 3 * DEG;

            // Wing beats: when climbing, boosting with a rocket, or flying too slowly to stay up.
            float climb = Mth.clamp((float) v.y * 2.5f, 0f, 1f);
            float boost = Mth.clamp(accel * 10f, 0f, 1f);
            float stall = Mth.clamp((0.55f - speed) * 2f, 0f, 1f) * (1 - dive);
            float flapTarget = Math.max(climb, Math.max(boost, stall)) * flapCfg;
            flapAmount += (flapTarget - flapAmount) * (flapTarget > flapAmount ? 0.25f : 0.06f);
            flapPhase += 0.45f + flapAmount * 0.35f;
            float s = Mth.sin(flapPhase);
            float stroke = s > 0 ? s : s * 0.65f;                         // strong downstroke, softer upstroke
            tL += stroke * 34 * DEG * flapAmount;
            tS -= Math.max(0, -s) * 8 * DEG * flapAmount;                 // tuck a little on the upstroke
            tTL += -Mth.cos(flapPhase) * 22 * DEG * flapAmount;           // tips trail behind the beat
            tT += Mth.cos(flapPhase) * 5 * DEG * flapAmount;              // feathering twist

            windTarget = Mth.clamp((speed - 0.7f) * 1.5f, 0f, 1f);
            stiff = 0.24f;
            damp = 0.68f;
            if (!wasGliding) {                                            // snap open with a little overshoot
                spread.vel += 0.30f;
                tipLift.vel -= 0.10f;
                flapAmount = Math.max(flapAmount, 0.7f * flapCfg);
            }
        } else if (p.isSwimming() || p.isInWater()) {
            // ================= WATER: pressed flat =================
            tS = 3 * DEG;
            tL = 5 * DEG + Mth.sin(t * 0.09f) * 1.5f * DEG * live;
            tTL = -2 * DEG;
            flapAmount *= 0.8f;
        } else if (p.getAbilities().flying) {
            // ================= CREATIVE FLIGHT: half open, lazy beats =================
            flapPhase += 0.2f;
            float s = Mth.sin(flapPhase);
            tS = 62 * DEG;
            tL = 10 * DEG + s * 20 * DEG * Math.max(0.3f, flapCfg);
            tTL = -Mth.cos(flapPhase) * 12 * DEG;
        } else if (!onGround && !p.isPassenger() && !p.onClimbable()) {
            // ================= AIRBORNE (jump / fall, not gliding) =================
            float fall = Mth.clamp((float) -v.y * 1.4f, 0f, 1f);
            tS = Mth.lerp(fall, 14 * DEG, 58 * DEG);
            tL = Mth.lerp(fall, 14 * DEG, 24 * DEG);
            tL += Mth.sin(t * 0.95f) * 10 * DEG * fall;                  // balancing flutter
            tTL = Mth.lerp(fall, REST_TIP_LIFT, 10 * DEG) - Mth.cos(t * 0.95f) * 8 * DEG * fall;
            stiff = 0.2f;
        } else if (p.isCrouching()) {
            // ================= SNEAKING: tucked tight =================
            tS = 3 * DEG;
            tL = 6 * DEG + Mth.sin(t * 0.07f) * 1.2f * DEG * live;
            tTL = -8 * DEG;
        } else {
            // ================= ON THE GROUND: idle / walk / sprint =================
            float walk = Mth.clamp(p.walkAnimation.speed(), 0f, 1f);
            float walkPos = p.walkAnimation.position();
            float breathe = Mth.sin(t * 0.075f);

            float[] rest = restPose(cfg.idlePose);
            tS = rest[0] + (breathe * 0.5f + 0.5f) * 2.5f * DEG * live;
            tL = rest[1] + breathe * 1.5f * DEG * live;
            tTL = rest[2] + Mth.sin(t * 0.075f - 0.9f) * 2 * DEG * live; // tips breathe a beat later

            // Bounce with your steps; tips swing a little behind.
            tL += Mth.abs(Mth.cos(walkPos * 0.6662f)) * 4 * DEG * walk;
            tS += Mth.sin(walkPos * 0.6662f) * 2 * DEG * walk;
            tTL += Mth.sin(walkPos * 0.6662f - 0.8f) * 5 * DEG * walk;
            if (p.isSprinting()) {                                       // streamlined: in and back
                tS -= 3 * DEG;
                tL += 10 * DEG;
                tTL -= 6 * DEG;
            }

            boolean still = walk < 0.08f;

            // Occasional shake-out.
            if (ruffleTick < 0 && still && live > 0 && --ruffleCooldown <= 0) ruffleTick = 0;
            if (ruffleTick >= 0) {
                float env = Mth.sin(ruffleTick / (float) RUFFLE_LENGTH * Mth.PI);
                ruffleNow = env * live;
                tS += 16 * DEG * env * live;
                tL += Mth.sin(ruffleTick * 2.2f) * 7 * DEG * env * live;
                tTL += Mth.sin(ruffleTick * 2.2f + 1.2f) * 9 * DEG * env * live;
                if (++ruffleTick > RUFFLE_LENGTH) {
                    ruffleTick = -1;
                    ruffleCooldown = 140 + p.getRandom().nextInt(260);
                }
            }

            // Rare big stretch while standing still: open wide, hold, tremble, fold back.
            if (stretchTick < 0 && ruffleTick < 0 && still && live > 0 && --stretchCooldown <= 0) stretchTick = 0;
            if (stretchTick >= 0) {
                float k = stretchTick / (float) STRETCH_LENGTH;
                float env = k < 0.35f ? Mth.sin(k / 0.35f * Mth.HALF_PI)
                        : k < 0.65f ? 1f
                        : Mth.cos((k - 0.65f) / 0.35f * Mth.HALF_PI);
                tS = Mth.lerp(env, tS, 80 * DEG);
                tL = Mth.lerp(env, tL, 18 * DEG);
                tTS = Mth.lerp(env, tTS, 8 * DEG);
                tTL = Mth.lerp(env, tTL, 12 * DEG);
                tL += Mth.sin(stretchTick * 0.9f) * 1.5f * DEG * env;
                if (!still) stretchTick = -1;
                else if (++stretchTick > STRETCH_LENGTH) {
                    stretchTick = -1;
                    stretchCooldown = 900 + p.getRandom().nextInt(1200);
                }
            }

            // Landing: flare out to brake, then settle.
            if (!wasOnGround && lastFallSpeed > 0.35f) {
                float impact = Math.min(lastFallSpeed, 1.4f);
                spread.vel += impact * 0.22f;
                tipLift.vel += impact * 0.12f;
            }
            flapAmount *= 0.8f;
        }

        if (!gliding && wasGliding) {                                    // folding up after a flight
            spread.vel -= 0.10f;
            tipLift.vel -= 0.08f;
        }

        spread.step(tS, stiff, damp);
        lift.step(tL, stiff, damp);
        twist.step(tT, stiff, damp);
        // The tip segment is a bit looser, so it follows through.
        tipSpread.step(tTS, stiff * 0.8f, damp + 0.04f);
        tipLift.step(tTL, stiff * 0.8f, damp + 0.04f);

        spread.clamp(0f, 105 * DEG);
        lift.clamp(-15 * DEG, 70 * DEG);
        tipLift.clamp(-35 * DEG, 45 * DEG);
        tipSpread.clamp(-20 * DEG, 25 * DEG);

        ruffleOut = ruffleNow;
        windOut += (windTarget - windOut) * 0.1f;
        lastTick = p.tickCount;
        lastSpeed = speed;
        lastFallSpeed = (float) Math.max(0, -v.y);
        wasGliding = gliding;
        wasOnGround = onGround;
    }


    /** Standing rest pose {spread, lift, tipLift} for the "Idle pose" setting. */
    private static float[] restPose(String id) {
        if ("relaxed".equalsIgnoreCase(id)) return new float[]{16 * DEG, 16 * DEG, 2 * DEG};
        if ("proud".equalsIgnoreCase(id)) return new float[]{30 * DEG, 24 * DEG, 10 * DEG};
        return new float[]{REST_SPREAD, REST_LIFT, REST_TIP_LIFT};
    }

    public void fill(WingPose out, float pt) {
        out.set(spread.get(pt), lift.get(pt), twist.get(pt), tipSpread.get(pt), tipLift.get(pt));
        out.time = lastTick + pt;
        out.ruffle = ruffleOut;
        out.wind = windOut;
    }

    private static final class Spring {
        float pos, prev, vel;

        Spring(float start) { pos = prev = start; }

        void step(float target, float stiffness, float damping) {
            prev = pos;
            vel += (target - pos) * stiffness;
            vel *= damping;
            pos += vel;
        }

        void clamp(float min, float max) {
            if (pos < min) { pos = min; vel = Math.max(vel, 0); }
            if (pos > max) { pos = max; vel = Math.min(vel, 0); }
        }

        float get(float pt) { return Mth.lerp(pt, prev, pos); }
    }
}
