package dev.winglytra.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.winglytra.WingColors;
import dev.winglytra.WingConfig;
import dev.winglytra.WingPose;
import dev.winglytra.WingRenderState;
import dev.winglytra.WingRig;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;

/**
 * Draws Wing-Lytra's wings on the owner: every feather is a solid extruded mesh ({@link FeatherMesh}) placed by
 * {@link WingRig}, attached to the (possibly Fresh-Animations-animated) body, coloured by {@link WingColors}.
 */
public final class WingLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Our own namespace: vanilla elytra retextures, capes and Vanilla Tweaks never touch these. */
    public static final Identifier TEXTURE_LIGHT = Identifier.fromNamespaceAndPath("winglytra", "textures/entity/wing_atlas.png");
    public static final Identifier TEXTURE_ORIGINAL = Identifier.fromNamespaceAndPath("winglytra", "textures/entity/wing_atlas_original.png");
    /** Neutral grey version of the light feathers, tinted per vertex by the colour presets. */
    public static final Identifier TEXTURE_TINT = Identifier.fromNamespaceAndPath("winglytra", "textures/entity/wing_atlas_tint.png");

    private final float[] tmp = new float[6];
    private final Quaternionf rot = new Quaternionf();

    public WingLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    public static Identifier texture(WingColors.Preset p) {
        return switch (p.texture()) {
            case LIGHT -> TEXTURE_LIGHT;
            case ORIGINAL -> TEXTURE_ORIGINAL;
            case TINT -> TEXTURE_TINT;
        };
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        WingRenderState wings = (WingRenderState) state;
        if (!wings.winglytra$showWings() || state.isInvisible) return;

        WingConfig cfg = WingConfig.get();
        RenderType type = RenderTypes.entityCutout(texture(WingColors.preset(cfg.colorPreset)));
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0f);
        WingPose wp = wings.winglytra$pose();
        float density = WingRig.density(cfg.featherDensity);
        float thickness = cfg.featherThickness;

        pose.pushPose();
        // Follow the body exactly as it is drawn this frame. With Fresh Animations, EMF animates the model
        // root and body parts, so the wings bob, lean and crouch along with the body.
        PlayerModel parent = getParentModel();
        parent.root().translateAndRotate(pose);
        parent.body.translateAndRotate(pose);

        // Wing size: scale everything about the shoulder hinge, so bigger wings still attach at the same spot.
        float size = cfg.wingSize;
        if (Math.abs(size - 1f) > 0.001f) {
            pose.translate(0, WingRig.HINGE_Y / 16f, WingRig.HINGE_Z / 16f);
            pose.scale(size, size, size);
            pose.translate(0, -WingRig.HINGE_Y / 16f, -WingRig.HINGE_Z / 16f);
        }

        for (int i = 0; i < WingRig.FEATHERS.length; i++) {
            if (!WingRig.visible(wp, i, density)) continue;
            WingRig.pose(wp, i, tmp);
            WingRig.Feather f = WingRig.FEATHERS[i];
            // Each feather gets its own ramp: the lambda runs later, when the frame is drawn.
            WingColors.Ramp ramp = new WingColors.Ramp();
            WingColors.fill(ramp, cfg, f.t(), f.sprite() == WingRig.ROOT, wp.time);
            submitFeather(pose, collector, type, FeatherMesh.get(f.sprite(), false), tmp[0], tmp[1], tmp[2], tmp[3], tmp[4], tmp[5], light, overlay, thickness, ramp);
            submitFeather(pose, collector, type, FeatherMesh.get(f.sprite(), true), -tmp[0], tmp[1], tmp[2], tmp[3], -tmp[4], -tmp[5], light, overlay, thickness, ramp);
        }
        pose.popPose();
    }

    /** Same transform order as a ModelPart: translate to the pivot, rotate Z-Y-X, scale texels to model size. */
    private void submitFeather(PoseStack pose, SubmitNodeCollector collector, RenderType type, FeatherMesh mesh,
                               float x, float y, float z, float xr, float yr, float zr, int light, int overlay,
                               float thickness, WingColors.Ramp ramp) {
        pose.pushPose();
        pose.translate(x / 16f, y / 16f, z / 16f);
        pose.rotate(rot.rotationZYX(zr, yr, xr));
        float s = WingRig.SCALE / 16f;
        pose.scale(s, s, s);
        collector.submitCustomGeometry(pose, type, (p, vc) -> mesh.emit(p, vc, light, overlay, thickness, ramp));
        pose.popPose();
    }
}
