package com.abyssalrpg.client.weapon.cultivation.frostsword;

import com.abyssalrpg.util.SmoothAnimMath;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Isolated 2-Segment Articulated Bent-Elbow Arm Rig for **Băng Hồn Cổ Kiếm** (`frostsword` package only).
 * Mirrors Katana's exact 2-segment arm geometry (Upper Arm 6px + Bent Forearm 6px + seamless inner elbow plug,
 * Classic 4px & Slim Alex 3px + outer sleeves) WITHOUT modifying Katana, Togetsu, or any shared weapon rig!
 */
public final class FrostSwordBentArmRig {
    private static final Set<Direction> NO_DOWN = EnumSet.of(
            Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP);
    private static final Set<Direction> ONLY_DOWN = EnumSet.of(Direction.DOWN);

    private FrostSwordBentArmRig() {}

    public static final class ElbowPose {
        public float weight;
        public float rightElbX, rightElbY, rightElbZ;
        public float leftElbX, leftElbY, leftElbZ;

        public void reset() {
            weight = 0.0F;
            rightElbX = rightElbY = rightElbZ = 0.0F;
            leftElbX = leftElbY = leftElbZ = 0.0F;
        }
    }

    public static final class BentArms {
        public final ModelPart rightUpperArm;
        public final ModelPart rightForearm;
        public final ModelPart rightUpperSleeve;
        public final ModelPart rightForeSleeve;
        public final ModelPart leftUpperArm;
        public final ModelPart leftForearm;
        public final ModelPart leftUpperSleeve;
        public final ModelPart leftForeSleeve;
        private final List<ModelPart> rootParts;

        BentArms(ModelPart root) {
            this.rightUpperArm = root.getChild("fs_right_upper_arm");
            this.rightForearm = this.rightUpperArm.getChild("fs_right_forearm");
            this.rightUpperSleeve = root.getChild("fs_right_upper_sleeve");
            this.rightForeSleeve = this.rightUpperSleeve.getChild("fs_right_fore_sleeve");
            this.leftUpperArm = root.getChild("fs_left_upper_arm");
            this.leftForearm = this.leftUpperArm.getChild("fs_left_forearm");
            this.leftUpperSleeve = root.getChild("fs_left_upper_sleeve");
            this.leftForeSleeve = this.leftUpperSleeve.getChild("fs_left_fore_sleeve");
            this.rootParts = ImmutableList.of(
                    this.rightUpperArm, this.rightUpperSleeve,
                    this.leftUpperArm, this.leftUpperSleeve);
            setVisible(false);
        }

        public List<ModelPart> allParts() {
            return this.rootParts;
        }

        public void setVisible(boolean visible) {
            this.rightUpperArm.visible = visible;
            this.rightUpperSleeve.visible = visible;
            this.leftUpperArm.visible = visible;
            this.leftUpperSleeve.visible = visible;
        }

        public void syncFrom(ModelPart vanillaRightArm, ModelPart vanillaLeftArm,
                             boolean showRightArm, boolean showLeftArm,
                             boolean showRightSleeve, boolean showLeftSleeve,
                             float rElbX, float rElbY, float rElbZ,
                             float lElbX, float lElbY, float lElbZ) {
            this.rightUpperArm.copyFrom(vanillaRightArm);
            this.rightUpperSleeve.copyFrom(vanillaRightArm);
            this.leftUpperArm.copyFrom(vanillaLeftArm);
            this.leftUpperSleeve.copyFrom(vanillaLeftArm);

            this.rightUpperArm.visible = showRightArm;
            this.rightUpperSleeve.visible = showRightArm && showRightSleeve;
            this.leftUpperArm.visible = showLeftArm;
            this.leftUpperSleeve.visible = showLeftArm && showLeftSleeve;

            this.rightForearm.xRot = rElbX;
            this.rightForearm.yRot = rElbY;
            this.rightForearm.zRot = rElbZ;
            this.rightForeSleeve.xRot = rElbX;
            this.rightForeSleeve.yRot = rElbY;
            this.rightForeSleeve.zRot = rElbZ;

            this.leftForearm.xRot = lElbX;
            this.leftForearm.yRot = lElbY;
            this.leftForearm.zRot = lElbZ;
            this.leftForeSleeve.xRot = lElbX;
            this.leftForeSleeve.yRot = lElbY;
            this.leftForeSleeve.zRot = lElbZ;
        }
    }

    public static BentArms createBentArms(boolean slim) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        float w = slim ? 3.0F : 4.0F;
        float rX = slim ? -2.0F : -3.0F;
        float lX = -1.0F;
        float shY = slim ? 2.5F : 2.0F;

        addSegmentedSkinArm(root, "fs_right_upper_arm", "fs_right_forearm",
                40, 16, rX, w, -5.0F, shY, CubeDeformation.NONE, true);
        addSegmentedSkinArm(root, "fs_right_upper_sleeve", "fs_right_fore_sleeve",
                40, 32, rX, w, -5.0F, shY, new CubeDeformation(0.25F), false);

        addSegmentedSkinArm(root, "fs_left_upper_arm", "fs_left_forearm",
                32, 48, lX, w, 5.0F, shY, CubeDeformation.NONE, true);
        addSegmentedSkinArm(root, "fs_left_upper_sleeve", "fs_left_fore_sleeve",
                48, 48, lX, w, 5.0F, shY, new CubeDeformation(0.25F), false);

        return new BentArms(LayerDefinition.create(mesh, 64, 64).bakeRoot());
    }

    private static void addSegmentedSkinArm(PartDefinition root, String upperName, String foreName,
                                            int u, int v, float boxX, float w, float pivotX, float pivotY,
                                            CubeDeformation deform, boolean exactSkinCaps) {
        CubeListBuilder upperCubes = CubeListBuilder.create();
        if (exactSkinCaps) {
            upperCubes.texOffs(u, v).addBox(boxX, -2.0F, -2.0F, w, 6.0F, 4.0F, NO_DOWN);
            upperCubes.texOffs(u, v + 6).addBox(boxX, -2.0F, -2.0F, w, 6.0F, 4.0F, ONLY_DOWN);
        } else {
            upperCubes.texOffs(u, v).addBox(boxX, -2.0F, -2.0F, w, 6.0F, 4.0F, deform);
        }
        PartDefinition upper = root.addOrReplaceChild(upperName, upperCubes, PartPose.offset(pivotX, pivotY, 0.0F));

        CubeListBuilder foreCubes = CubeListBuilder.create();
        if (exactSkinCaps) {
            foreCubes.texOffs(u, v + 6).addBox(boxX, 0.0F, -2.0F, w, 6.0F, 4.0F, NO_DOWN);
            foreCubes.texOffs(u, v).addBox(boxX, 0.0F, -2.0F, w, 6.0F, 4.0F, ONLY_DOWN);
            // Seamless inner elbow plug (-0.03px) keeps the elbow 100% solid at any bend angle!
            foreCubes.texOffs(u, v + 4).addBox(boxX, -0.90F, -2.0F, w, 2.0F, 4.0F, new CubeDeformation(-0.03F));
        } else {
            foreCubes.texOffs(u, v + 6).addBox(boxX, 0.0F, -2.0F, w, 6.0F, 4.0F, deform);
        }
        upper.addOrReplaceChild(foreName, foreCubes, PartPose.offset(0.0F, 4.0F, 0.0F));
    }

    /**
     * Evaluates smooth 60+ FPS bent-elbow angles for Frost Sword riding (`hai tay chắp sau lưng`)
     * and Telekinetic Slash / Myriad Swords Sword-Seal gestures. Returns false if inactive.
     */
    public static boolean evaluateElbowPose(Player player, ElbowPose out) {
        out.reset();
        FrostSwordClientState.SyncedPlayerVisual vis = FrostSwordClientState.getVisual(player.getId());
        if (vis == null) return false;

        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float mountBlend = SmoothAnimMath.smoothstep(Mth.lerp(pt, vis.prevMountBlend, vis.mountBlend));
        float comboBlend = SmoothAnimMath.smoothstep(Mth.lerp(pt, vis.prevComboBlend, vis.comboBlend));
        float ultBlend = SmoothAnimMath.smoothstep(Mth.lerp(pt, vis.prevUltBlend, vis.ultBlend));

        float activeWeight = Math.max(mountBlend, Math.max(comboBlend, ultBlend));
        if (activeWeight <= 0.01F) return false;

        out.weight = activeWeight;
        float rEx = 0.0F, rEy = 0.0F, rEz = 0.0F;
        float lEx = 0.0F, lEy = 0.0F, lEz = 0.0F;

        // 1. Base Sword-Soaring stance: BOTH forearms fold gracefully inward at the elbows behind the small of the back!
        if (mountBlend > 0.01F) {
            rEx = Mth.lerp(mountBlend, rEx, +0.36F);
            rEz = Mth.lerp(mountBlend, rEz, -0.92F);
            lEx = Mth.lerp(mountBlend, lEx, +0.36F);
            lEz = Mth.lerp(mountBlend, lEz, +0.92F);
        }

        // 2. Telekinetic Flying Slash: Katana-style crisp bent-elbow sword-finger command on right arm!
        if (comboBlend > 0.01F && ultBlend < 0.25F) {
            float trEx, trEz;
            if (vis.comboStep == 1) {
                trEx = -0.52F;
                trEz = -0.26F;
            } else if (vis.comboStep == 2) {
                trEx = -0.56F;
                trEz = -0.14F;
            } else {
                trEx = -0.24F;
                trEz = -0.06F;
            }
            rEx = Mth.lerp(comboBlend, rEx, trEx);
            rEy = Mth.lerp(comboBlend, rEy, 0.0F);
            rEz = Mth.lerp(comboBlend, rEz, trEz);
        }

        // 3. Myriad Swords Return: Left forearm stays gracefully folded behind lower back (`vắt sau lưng`);
        //    Right forearm raises skyward then snaps through a whip-like downward flick (`vẩy xuống`)!
        if (ultBlend > 0.01F) {
            float ut = vis.ultPhaseTicks + pt;
            float tlEx = +0.36F;
            float tlEz = +0.92F;

            float trEx, trEz;
            if (ut < 84.0F) {
                float raise = SmoothAnimMath.easeInOutCubic(Mth.clamp(ut / 22.0F, 0.0F, 1.0F));
                trEx = Mth.lerp(raise, -0.52F, -0.18F);
                trEz = Mth.lerp(raise, -0.18F, -0.04F);
            } else if (ut < 98.0F) {
                float flick = SmoothAnimMath.easeInOutCubic(Mth.clamp((ut - 84.0F) / 10.0F, 0.0F, 1.0F));
                float whipArc = Mth.sin(flick * Mth.PI);
                trEx = Mth.lerp(flick, -0.18F, -0.08F) - whipArc * 0.34F;
                trEz = Mth.lerp(flick, -0.04F, -0.10F);
            } else {
                float settle = SmoothAnimMath.easeInOutCubic(Mth.clamp((ut - 98.0F) / 10.0F, 0.0F, 1.0F));
                trEx = Mth.lerp(settle, -0.08F, -0.24F);
                trEz = Mth.lerp(settle, -0.10F, -0.08F);
            }
            rEx = Mth.lerp(ultBlend, rEx, trEx);
            rEz = Mth.lerp(ultBlend, rEz, trEz);
            lEx = Mth.lerp(ultBlend, lEx, tlEx);
            lEz = Mth.lerp(ultBlend, lEz, tlEz);
        }

        out.rightElbX = rEx;
        out.rightElbY = rEy;
        out.rightElbZ = rEz;
        out.leftElbX = lEx;
        out.leftElbY = lEy;
        out.leftElbZ = lEz;
        return true;
    }
}
