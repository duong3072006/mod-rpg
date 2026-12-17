# Weapon Proportions, Grip Pivots & Display Calibration

Standard Blockbench (`16 units = 1.0 block`) geometry guidelines for 3D GeckoLib weapons in `chroniclekeeps`.

---

## 1. Weapon Class Proportions (Blockbench Units)

| Weapon Archetype | Total Length (`Y`) | Guard / Head Width | Blade Thickness | Grip Length | `root [0,0,0]` Placement |
| :--- | :---: | :---: | :---: | :---: | :--- |
| **Longsword / Demon Sword** | `38 – 45` | `7.5 – 10.0` | `0.8 – 1.4` | `8.0 – 9.5` | Upper grip, `1.5u` below crossguard |
| **Katana / Blood Blade** | `42 – 48` | `4.5 – 6.5` | `0.7 – 1.2` | `9.5 – 11.5` | Upper grip, `1.5–2.0u` below tsuba |
| **Greatsword / Heavy Blade** | `48 – 56` | `10.0 – 13.5` | `1.2 – 2.0` | `10.5 – 13.0` | Upper-mid grip, `2.0u` below guard |
| **Dual-Wield Sword / Scythe** | `30 – 38` | `6.0 – 8.5` | `0.8 – 1.2` | `7.5 – 8.5` | Upper grip, `1.5u` below guard |
| **War Scythe / Polearm / Trident** | `52 – 64` | `12.0 – 20.0` | `1.0 – 1.6` | `30.0 – 42.0` | Upper-middle shaft (`~55–65%` up shaft) |
| **Greatbow / Longbow** | `40 – 50` | `10.0 – 14.0` (depth) | `1.2 – 1.8` | `6.5 – 8.0` | Exact center of bow grip (`Y=0`) |

---

## 2. Bone Hierarchy Best Practices

Keep bone trees clean so both static weapons and animated parts (floating orbs, spinning rings, folding blades, energy ribbons) rig effortlessly:

```text
root [pivot: 0, 0, 0]                # LOCKED at [0,0,0] in THIRD_PERSON!
└── weapon_pivot [pivot: 0, 0, 0]    # Used for F1 swing/flourish offsets
    ├── grip                         # Wrapped leather + metal collar rings
    │   └── pommel                   # Counterweight / hollow ring / chain tail
    ├── crossguard                   # Guard frame, side spikes, horns
    │   └── core_orb (optional)      # Separate bone if pulsing/rotating in skills
    └── blade_base                   # Ricasso / hollow neck / collar
        └── blade_main               # Beveled central ridge + tapered tip
            └── blade_tip
```

- **Overlap Rule:** Every parent-to-child contact MUST have `>= 0.35` units of geometric overlap.
- **No Flat 0-Thickness Planes:** Give thin blades or spikes at least `0.4–0.8` units of depth (or layered stepped bevels) so they stay crisp from every angle in `6views`.

---

## 3. Baseline Display JSON Calibration (`models/item/<weapon_id>.json`)

Starting values for a `~42–45` unit sword with `root` at the upper grip (`Y=0` at hand center, blade along `+Y`, pommel along `-Y`). Always verify in-game in both F1 and F5 and fine-tune by `±0.5–1.5`:

```json
{
  "parent": "builtin/entity",
  "gui_light": "front",
  "display": {
    "thirdperson_righthand": {
      "rotation": [0, 0, 0],
      "translation": [0, 0.5, 1.0],
      "scale": [0.85, 0.85, 0.85]
    },
    "thirdperson_lefthand": {
      "rotation": [0, 0, 0],
      "translation": [0, 0.5, 1.0],
      "scale": [0.85, 0.85, 0.85]
    },
    "firstperson_righthand": {
      "rotation": [-8, -12, 4],
      "translation": [1.5, 1.0, -1.0],
      "scale": [0.72, 0.72, 0.72]
    },
    "firstperson_lefthand": {
      "rotation": [-8, 12, -4],
      "translation": [1.5, 1.0, -1.0],
      "scale": [0.72, 0.72, 0.72]
    },
    "ground": {
      "rotation": [0, 0, 45],
      "translation": [0, 3.0, 0],
      "scale": [0.55, 0.55, 0.55]
    },
    "gui": {
      "rotation": [0, 0, -45],
      "translation": [-1.8, -1.8, 0],
      "scale": [0.46, 0.46, 0.46]
    },
    "fixed": {
      "rotation": [0, 180, -45],
      "translation": [-1.8, -1.8, 0],
      "scale": [0.55, 0.55, 0.55]
    }
  }
}
```

### Troubleshooting Checklist
- **F5 hand slips onto guard or below grip:** Adjust `root` Y offset in `.geo.json` (preferred) or `thirdperson_*` `translation[1]` by `±0.5–2.0`.
- **GUI tip or pommel cropped off:** Lower `gui.scale` (`0.40–0.46`) and nudge `gui.translation` diagonally toward center.
- **Hotbar icon bobbing/rotating during combat:** Verify `GeoItemRenderer` skips animations and resets all bone snapshots for `GUI`, `FIXED`, and `GROUND`.
