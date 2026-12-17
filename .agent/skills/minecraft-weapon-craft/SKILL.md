---
name: minecraft-weapon-craft
description: End-to-end 3D GeckoLib 4.9.6 weapon craftsmanship pipeline for Minecraft Fabric 1.21.1 (Java 21). Use when modeling, UV-texturing (2X nearest-neighbor + PBR-style shading), rigging, calibrating F1/F5/GUI display poses, locking Hotbar/GUI icons static, implementing synchronized F1/F5 combat combos and server-authoritative weapon skills, or auditing/fixing custom 3D weapons.
---

# Minecraft Weapon Craft (`minecraft-weapon-craft`)

Production skill for crafting **1:1 model-sheet faithful, razor-sharp, F1/F5-synchronized 3D GeckoLib weapons** in **Minecraft Fabric 1.21.1 / Java 21 / GeckoLib 4.9.6**.

> **Load references on demand:**
> - Proportions by weapon class, grip pivot placement, F1/F5/GUI display calibration, static Hotbar lock -> [references/weapon_proportions_and_display.md](./references/weapon_proportions_and_display.md)
> - Java 21 `GeoItem`, `GeoItemRenderer` GUI lock, F1/F5 combo sync, Server-Authoritative skills & Organic VFX -> [references/combat_vfx_and_java21.md](./references/combat_vfx_and_java21.md)

---

## 1. Non-Negotiable Architecture & Craft Rules

1. **Strict Client/Server Split (`0` leaks):**
   - ALL item stats, attack damage/speed, cooldowns, Server-Authoritative skill hitboxes, damage calculations, knockback, status effects, raycasts, and loot tables MUST live in Server/Common packages.
   - ALL `GeoItemRenderer`, `GeoModel`, `AutoGlowingGeoLayer`, F1/F5 animation syncing, 3D world VFX rendering, `CameraShake`, FOV kick, and client Mixins MUST live under `client/`.
   - **ZERO** `net.minecraft.client.*`, `com.mojang.blaze3d.*`, `software.bernie.geckolib.renderer.*`, or `software.bernie.geckolib.model.*` imports in any non-client Java file.
2. **Preserve Existing Mod Assets:**
   - Never break or overwrite unrelated weapons, mobs, NPCs, structures, or loot tables when creating or polishing a weapon.
3. **100% Static Hotbar / GUI / Dropped-Item Lock:**
   - Inside `GeoItemRenderer`, whenever `renderPerspective` is `GUI`, `FIXED`, or `GROUND`, skip `handleAnimations` (or freeze) AND recursively reset all `GeoBone` transforms to their `InitialSnapshot`. The weapon icon on the Hotbar and inventory MUST stay 100% motionless at all times.
4. **Organic & Physical VFX Policy (No Unrequested Magic Circles):**
   - **NEVER** draw glowing flat magic circles, geometric rune rings, concentric floor discs, or spinning sigils for dark, blood, demonic, or melee-focused weapons unless the user explicitly asks for arcane circles.
   - Favor raw physical/organic VFX: razor 3D slash ribbons, spatial X-rifts, organic non-additive blood puddles + 3D blood rain, flying stone/marble/crystal shards, and directional shock trails.
   - Always restore `RenderSystem` state (`enableCull`, `depthMask(true)`, `defaultBlendFunc`, `disableBlend`) cleanly after rendering custom 3D VFX.

---

## 2. 3D Geometry & Grip Pivot Standards (`.geo.json`)

1. **Format:** Bedrock/GeckoLib `format_version: "1.12.0"` with `minecraft:geometry` array.
2. **Grip-Centered Root (`root [0, 0, 0]`):**
   - Place `root` at `[0, 0, 0]` centered on the **upper third of the handle/grip (approx. `1.5–2.5` units below the crossguard)** so the player's fist wraps cleanly around the grip in F5 (`thirdperson_righthand`/`lefthand`) without sinking into the crossguard or floating off the handle.
   - Blade extends straight along **`+Y`**, pommel extends toward **`-Y`**, sharp cutting edges face **`-Z` / `+Z`** (or consistent symmetrical profile aligned with display JSON).
3. **Joint Overlap & Anti-Gap Rule (`overlap >= 0.35` units):**
   - Every adjacent segment (pommel -> grip -> guard -> ricasso -> blade -> tip) MUST overlap by `>= 0.35` units to prevent hairline gaps or floating cubes at any camera angle.
4. **Crisp Silhouette & Razor Profile:**
   - Always verify `SIDE VIEW` thickness: blades should taper to razor-thin beveled profiles (`0.6–1.4` units thick) with protruding guards/gems clearly readable in side profile — never chunky flat paddles.

---

## 3. Texture 2X Nearest-Neighbor & Emissive Glowmask Standards

1. **Pixel Density & Shading ([scripts/vanilla_pbr_tex.py](./scripts/vanilla_pbr_tex.py)):**
   - Paint at crisp **2X pixel density (`2px` per `1` unit)** or clean integer UV multiples (`64×64`, `128×128`, `256×256`) using **100% `Nearest-Neighbor`** (ZERO blur, ZERO muddy airbrush).
   - Use directional specular highlights along blade edges/central ridge, subtle micro-noise for forged steel/cracked marble/wrapped leather, and ambient occlusion near crossguard joints.
2. **Strict `_glowmask.png` Discipline (`AutoGlowingGeoLayer`):**
   - Only truly luminous accents (gem cores, molten cracks, energy veins, glowing eyes/runes) get `alpha = 255`.
   - **ALL** steel blades, marble/stone surfaces, bone, leather grips, copper/iron guards, and pommels MUST stay **`alpha = 0`** so world lighting and shaders shade them realistically.
   - Keep total emissive area strictly `< 25%` of canvas (ideally `2%–15%`).

---

## 4. Display Calibration & Synchronized F1/F5 Combat

1. **Display JSON (`assets/<modid>/models/item/<weapon_id>.json`):**
   - **F5 (`thirdperson_righthand` / `lefthand`):** Fist grips handle tightly right below guard; pommel clearly visible below hand; guard never clips into forearm.
   - **F1 (`firstperson_righthand` / `lefthand`):** Crisp heroic angle showing guard/core and blade length without blocking the center crosshair `+`.
   - **GUI:** Rotated cleanly (typically `45°` diagonal) and scaled so tip-to-pommel fits completely inside the 16×16 slot with zero clipping.
2. **F1 + F5 Synchronized Combos (`.animation.json` `format_version: "1.8.0"`):**
   - In `THIRD_PERSON`, lock `root position = [0, 0, 0]` so the weapon stays anchored in the player's hand while coordinating with `BipedEntityModel` arm swings and 3D slash ribbons.
   - In `FIRST_PERSON`, cancel jarring vanilla swing jitter and keep the full blade readable across the screen.
   - **Zero Orphan Bones:** Every bone animated in `.animation.json` MUST exist verbatim in `.geo.json`.

---

## 5. Mandatory 4-Gate Execution & Verification Workflow

Execute these 4 gates in strict sequence on every new weapon or revision:

1. **Gate 1 — Geometry, Animation, Display & Texture Audit:**
   ```bash
   python .agent/skills/minecraft-weapon-craft/scripts/geo_validator.py ^
     --geo src/main/resources/assets/<modid>/geo/item/<weapon_id>.geo.json ^
     --anim src/main/resources/assets/<modid>/animations/item/<weapon_id>.animation.json ^
     --tex src/main/resources/assets/<modid>/textures/item/<weapon_id>.png ^
     --glow src/main/resources/assets/<modid>/textures/item/<weapon_id>_glowmask.png ^
     --display src/main/resources/assets/<modid>/models/item/<weapon_id>.json
   ```
   -> MUST achieve **`RESULT: PASS (0 errors)`**.
2. **Gate 2 — Client/Server Split Audit:**
   ```bash
   python .agent/skills/minecraft-weapon-craft/scripts/geo_validator.py --check-server-split src/main/java
   ```
   -> MUST achieve **`RESULT: PASS (0 errors)`**.
3. **Gate 3 — Visual 6-View & Hero 3/4 Preview Render:**
   ```bash
   python .agent/skills/minecraft-weapon-craft/scripts/preview_renderer.py ^
     --geo src/main/resources/assets/<modid>/geo/item/<weapon_id>.geo.json ^
     --tex src/main/resources/assets/<modid>/textures/item/<weapon_id>.png ^
     --glow src/main/resources/assets/<modid>/textures/item/<weapon_id>_glowmask.png ^
     --out-prefix <weapon_id>
   ```
   -> Inspect `<weapon_id>_6views.png` and `<weapon_id>_hero34.png` side-by-side against the Model Sheet (check silhouette taper, side thickness, guard width, grip-to-blade ratio, texture crispness, and glowmask precision).
4. **Gate 4 — Resource Pack Sync & Gradle Build:**
   - Sync `resourcepacks_out/` if present in the repo.
   - Run `.\gradlew.bat build --no-daemon` -> MUST achieve **`BUILD SUCCESSFUL` (0 errors)**.
   - Report created/modified files, exact dimensions (`H × W × D` units), audit status, and test commands (`/give @p abyssalrpg:<weapon_id>`).
