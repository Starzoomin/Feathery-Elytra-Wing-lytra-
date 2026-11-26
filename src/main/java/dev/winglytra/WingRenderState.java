package dev.winglytra;

/** Duck interface added to HumanoidRenderState. */
public interface WingRenderState {
    /** True when Wing-Lytra's own wings should be drawn for this player this frame. */
    boolean winglytra$showWings();
    void winglytra$setShowWings(boolean value);
    /** The wing pose for this frame. */
    WingPose winglytra$pose();
}
