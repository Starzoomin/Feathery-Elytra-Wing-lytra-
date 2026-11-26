package dev.winglytra.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.winglytra.WingColors;
import dev.winglytra.WingLytra;
import dev.winglytra.WingRig;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * A feather sprite extruded into a solid, like a held item: front + back face over the whole sprite, plus a side wall
 * on every pixel edge that borders transparency. Each wall is textured with the pixel it belongs to, so the feather
 * has real thickness and its rim shows its own colours.
 *
 * Mesh units are atlas texels; the quill is at y = 0, the tip at y = h, centred on x = 0, thickness 2 texels.
 */
public final class FeatherMesh {
    /** Atlas alpha above this counts as solid (matches the cutout pipeline's 0.1 threshold). */
    private static final int SOLID_ALPHA = 26;
    private static final float HALF_THICK = 1.0f;   // 2 texels thick: a solid, chunky feather
    /** Front/back faces are cut into strips this many texels long, so colour gradients run smoothly. */
    private static final int STRIP = 2;

    // Per quad: 4 vertices x (x, y, z, u, v) + normal (nx, ny, nz)
    private final float[] verts;
    private final float[] normals;
    private final int quads;
    /** Feather length in texels (quill at y = 0, tip at y = h), for the colour gradient. */
    private final float length;

    private FeatherMesh(List<float[]> vs, List<float[]> ns, float length) {
        this.length = length;
        quads = vs.size();
        verts = new float[quads * 20];
        normals = new float[quads * 3];
        for (int q = 0; q < quads; q++) {
            System.arraycopy(vs.get(q), 0, verts, q * 20, 20);
            System.arraycopy(ns.get(q), 0, normals, q * 3, 3);
        }
    }

    // ---------------------------------------------------------------- cache: [sprite][mirrored]

    private static FeatherMesh[][] meshes;

    public static FeatherMesh get(int sprite, boolean mirrored) {
        if (meshes == null) meshes = buildAll();
        return meshes[sprite][mirrored ? 1 : 0];
    }

    private static FeatherMesh[][] buildAll() {
        boolean[][] solid = loadMask();
        FeatherMesh[][] out = new FeatherMesh[WingRig.SPRITES.length][2];
        for (int s = 0; s < WingRig.SPRITES.length; s++) {
            out[s][0] = build(WingRig.SPRITES[s], solid, false);
            out[s][1] = build(WingRig.SPRITES[s], solid, true);
        }
        return out;
    }

    /** The light and original atlases share the exact same alpha, so one mask serves both. */
    private static boolean[][] loadMask() {
        int n = WingRig.ATLAS_SIZE;
        boolean[][] solid = new boolean[n][n];
        try (InputStream in = FeatherMesh.class.getResourceAsStream("/assets/winglytra/textures/entity/wing_atlas.png")) {
            BufferedImage img = ImageIO.read(in);
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) solid[x][y] = (img.getRGB(x, y) >>> 24) >= SOLID_ALPHA;
        } catch (Exception e) {
            // Fall back to "every pixel solid": still renders (as flat-edged slabs) instead of crashing.
            WingLytra.LOG.error("Wing-Lytra: could not read the wing atlas alpha, feathers will have square edges", e);
            for (boolean[] col : solid) java.util.Arrays.fill(col, true);
        }
        return solid;
    }

    private static FeatherMesh build(int[] r, boolean[][] solid, boolean mirrored) {
        int sx = r[0], sy = r[1], w = r[2], h = r[3];
        float inv = 1f / WingRig.ATLAS_SIZE;
        List<float[]> vs = new ArrayList<>(), ns = new ArrayList<>();
        float m = mirrored ? -1 : 1;
        float x0 = -w / 2f, x1 = w / 2f;
        float u0 = sx * inv, u1 = (sx + w) * inv;

        // Front (toward the body, -z) and back (+z): the whole sprite; cutout trims it to the feather shape.
        // Cut into strips along the feather so the colour gradient (quill -> body -> tip) has vertices to live on.
        for (int y = 0; y < h; y += STRIP) {
            int ya = y, yb = Math.min(h, y + STRIP);
            float va = (sy + ya) * inv, vb = (sy + yb) * inv;
            quad(vs, ns, m, new float[]{x0, ya, -HALF_THICK, u0, va, x0, yb, -HALF_THICK, u0, vb, x1, yb, -HALF_THICK, u1, vb, x1, ya, -HALF_THICK, u1, va}, 0, 0, -1);
            quad(vs, ns, m, new float[]{x1, ya, HALF_THICK, u1, va, x1, yb, HALF_THICK, u1, vb, x0, yb, HALF_THICK, u0, vb, x0, ya, HALF_THICK, u0, va}, 0, 0, 1);
        }

        // Side walls on every solid pixel edge that borders an empty pixel.
        for (int py = 0; py < h; py++) for (int px = 0; px < w; px++) {
            if (!solid[sx + px][sy + py]) continue;
            float lx = x0 + px, rx = lx + 1, ty = py, by = py + 1;
            // sample a sliver inside this pixel so the wall shows exactly its colour
            float pu0 = (sx + px + 0.25f) * inv, pu1 = (sx + px + 0.75f) * inv;
            float pv0 = (sy + py + 0.25f) * inv, pv1 = (sy + py + 0.75f) * inv;
            if (px == 0 || !solid[sx + px - 1][sy + py])        // left wall (-x)
                quad(vs, ns, m, new float[]{lx, ty, -HALF_THICK, pu0, pv0, lx, ty, HALF_THICK, pu1, pv0, lx, by, HALF_THICK, pu1, pv1, lx, by, -HALF_THICK, pu0, pv1}, -1, 0, 0);
            if (px == w - 1 || !solid[sx + px + 1][sy + py])    // right wall (+x)
                quad(vs, ns, m, new float[]{rx, ty, HALF_THICK, pu0, pv0, rx, ty, -HALF_THICK, pu1, pv0, rx, by, -HALF_THICK, pu1, pv1, rx, by, HALF_THICK, pu0, pv1}, 1, 0, 0);
            if (py == 0 || !solid[sx + px][sy + py - 1])        // top wall (-y, quill end)
                quad(vs, ns, m, new float[]{lx, ty, HALF_THICK, pu0, pv0, lx, ty, -HALF_THICK, pu0, pv1, rx, ty, -HALF_THICK, pu1, pv1, rx, ty, HALF_THICK, pu1, pv0}, 0, -1, 0);
            if (py == h - 1 || !solid[sx + px][sy + py + 1])    // bottom wall (+y, tip end)
                quad(vs, ns, m, new float[]{lx, by, -HALF_THICK, pu0, pv0, lx, by, HALF_THICK, pu0, pv1, rx, by, HALF_THICK, pu1, pv1, rx, by, -HALF_THICK, pu1, pv0}, 0, 1, 0);
        }
        return new FeatherMesh(vs, ns, h);
    }

    /**
     * Adds a quad; when mirrored, x is flipped (and the normal with it). UVs stay, so the art mirrors too.
     * Flipping x also reverses the winding, so the vertex order is reversed too: otherwise the game's two-sided
     * lighting treats every face of the mirrored (right) wing as its back side and shades it dark.
     */
    private static void quad(List<float[]> vs, List<float[]> ns, float m, float[] q, float nx, float ny, float nz) {
        float[] out = new float[20];
        for (int i = 0; i < 4; i++) {
            int src = m < 0 ? 3 - i : i;
            System.arraycopy(q, src * 5, out, i * 5, 5);
            out[i * 5] *= m;
        }
        vs.add(out);
        ns.add(new float[]{nx * m, ny, nz});
    }

    // ---------------------------------------------------------------- drawing

    /** Emits the mesh untinted at default thickness. */
    public void emit(PoseStack.Pose pose, VertexConsumer vc, int light, int overlay) {
        WingColors.Ramp white = new WingColors.Ramp();
        white.flat = true;
        emit(pose, vc, light, overlay, 1f, white);
    }

    /**
     * Emits the mesh, transformed by the given pose (which already includes the feather's placement and scale).
     * @param thickness 1 = default; scales the feather's depth only
     * @param ramp      vertex colour along the feather (quill -> tip), multiplied into the texture
     */
    public void emit(PoseStack.Pose pose, VertexConsumer vc, int light, int overlay, float thickness, WingColors.Ramp ramp) {
        Matrix4f mat = pose.pose();
        Matrix3f nmat = pose.normal();
        Vector4f p = new Vector4f();
        Vector3f n = new Vector3f();
        float invLen = 1f / length;
        for (int q = 0; q < quads; q++) {
            n.set(normals[q * 3], normals[q * 3 + 1], normals[q * 3 + 2]);
            nmat.transform(n).normalize();
            for (int i = 0; i < 4; i++) {
                int o = q * 20 + i * 5;
                p.set(verts[o], verts[o + 1], verts[o + 2] * thickness, 1f);
                mat.transform(p);
                int color = ramp.at(verts[o + 1] * invLen);
                vc.addVertex(p.x, p.y, p.z, color, verts[o + 3], verts[o + 4], overlay, light, n.x, n.y, n.z);
            }
        }
    }

    public int quadCount() { return quads; }
}
