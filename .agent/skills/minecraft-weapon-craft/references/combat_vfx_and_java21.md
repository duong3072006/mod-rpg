# Java 21 / Fabric 1.21.1 / GeckoLib 4.9.6 Weapon Implementation Patterns

Reference patterns for rock-solid Client/Server separation, 100% static Hotbar icons, synchronized F1/F5 combos, and clean organic 3D VFX.

---

## 1. Strict Package Split

```text
src/main/java/com/<pkg>/chroniclekeeps/
├── item/
│   ├── ModItems.java                    # Common Item registration + Creative Tab
│   └── custom/<WeaponName>Item.java     # GeoItem + Server cooldown & skill dispatch
├── combat/
│   └── <WeaponName>SkillManager.java    # ServerTickEvents skill ticks, raycasts, damage, sounds
├── network/
│   └── <WeaponName>VfxPayload.java      # CustomPayload S2C record (no client imports!)
└── client/
    ├── render/item/
    │   ├── <WeaponName>Model.java       # GeoModel<WeaponItem>
    │   └── <WeaponName>Renderer.java    # GeoItemRenderer + AutoGlowingGeoLayer + GUI Lock
    └── vfx/
        └── <WeaponName>VfxRenderer.java # WorldRenderEvents.AFTER_TRANSLUCENT 3D VFX
```

**NEVER** import `MinecraftClient`, `GeoItemRenderer`, `RenderSystem`, `MatrixStack`, or `VertexConsumer` outside `client/`.

---

## 2. Mandatory 100% Static Hotbar / GUI / Ground Lock (`GeoItemRenderer`)

Always reset bone snapshots when rendering outside first/third-person hands so combat or idle animations never twitch on the Hotbar:

```java
public class ExampleWeaponRenderer extends GeoItemRenderer<ExampleWeaponItem> {
    public ExampleWeaponRenderer() {
        super(new ExampleWeaponModel());
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    private boolean isStaticPerspective() {
        return this.renderPerspective == ModelTransformationMode.GUI
            || this.renderPerspective == ModelTransformationMode.FIXED
            || this.renderPerspective == ModelTransformationMode.GROUND;
    }

    private static void resetBoneRecursive(GeoBone bone) {
        var snap = bone.getInitialSnapshot();
        if (snap != null) {
            bone.setRotX(snap.getRotX());
            bone.setRotY(snap.getRotY());
            bone.setRotZ(snap.getRotZ());
            bone.setPosX(snap.getOffsetX());
            bone.setPosY(snap.getOffsetY());
            bone.setPosZ(snap.getOffsetZ());
            bone.setScaleX(snap.getScaleX());
            bone.setScaleY(snap.getScaleY());
            bone.setScaleZ(snap.getScaleZ());
        }
        for (GeoBone child : bone.getChildBones()) {
            resetBoneRecursive(child);
        }
    }

    @Override
    public void actuallyRender(MatrixStack poseStack, ExampleWeaponItem animatable, BakedGeoModel model,
                               RenderLayer renderType, VertexConsumerProvider bufferSource,
                               VertexConsumer buffer, boolean isReRender, float partialTick,
                               int packedLight, int packedOverlay, int colour) {
        if (isStaticPerspective()) {
            for (GeoBone top : model.topLevelBones()) {
                resetBoneRecursive(top);
            }
        }
        super.actuallyRender(poseStack, animatable, model, renderType, bufferSource,
                             buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
    }
}
```

---

## 3. F1 / F5 Synchronized Combo & Skill Guidelines

1. **Server-Authoritative Skill Execution:**
   - Validate cooldown, target line-of-sight, wall collision (step-sweep raycast `0.4` block/step for dashes so players never clip through dungeon walls), and entity exclusions (never harm owner, tamed pets, allies, or immortal NPCs like `AstralRunesmithEntity`).
   - Broadcast a compact `CustomPayload` S2C packet so all nearby players in multiplayer see the exact same 3D VFX.
2. **F1 + F5 Animation Sync:**
   - Keep `root position = [0, 0, 0]` during `THIRD_PERSON` animations so the weapon stays glued to the player's grip while `BipedEntityModel` drives the arm arc.
   - Align 3D slash ribbon timing and arc angle directly with the swing apex frame.
3. **Organic 3D VFX & Clean `RenderSystem` State:**
   - For dark, demonic, blood, or raw physical weapons: **ZERO** flat magic circles, **ZERO** rune rings, **ZERO** geometric spinning floor discs.
   - For dark liquids (blood puddles), use standard **non-additive translucent alpha blending** so blood looks deep crimson-black rather than neon pink-white.
   - Always wrap custom `WorldRenderEvents.AFTER_TRANSLUCENT` draws in a `try / finally` block that restores `RenderSystem.enableCull()`, `RenderSystem.depthMask(true)`, `RenderSystem.defaultBlendFunc()`, and `RenderSystem.disableBlend()`.
