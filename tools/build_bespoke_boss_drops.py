#!/usr/bin/env python3
"""
Generates all 28 bespoke Boss Drop item textures as authentic Vanilla Minecraft
16x16 pixel art (Jappa 1.14-1.21 style):
  - Strictly 16x16 pixels, hard pixel alpha (0 or 255), ZERO 3D smooth shading
  - Strictly 5-7 discrete hue-shifted colors per sprite with crisp 1px colored outlines
  - Every item preserves its unique Boss-model-matched silhouette & palette (7 Bosses x 4)
  - Outputs a Minecraft-inventory-slot preview sheet so every sprite can be visually audited.
"""
import json
import os
from PIL import Image, ImageDraw

ROOT = r"c:\Users\Admin\Desktop\mod\mod-rpg"
TEX_DIR = os.path.join(ROOT, r"src\main\resources\assets\abyssalrpg\textures\item")
MOD_DIR = os.path.join(ROOT, r"src\main\resources\assets\abyssalrpg\models\item")
SHEET_OUT = r"C:\Users\Admin\.gemini\antigravity\brain\35082a06-9c6c-4727-bd57-7e4a72ec494f\scratch\mc16_boss_drops_sheet.png"


def rgba(hex_s):
    hex_s = hex_s.lstrip("#")
    return (int(hex_s[0:2], 16), int(hex_s[2:4], 16), int(hex_s[4:6], 16), 255)


# Each entry: (item_id, boss_label, palette_dict, 16x16 grid rows)
SPRITES = [
    # =========================================================================
    # 1. FENRIR — Frost Wolf (Arctic White/Ice-Blue Fur, Ivory Fang, Frost Claw, Cyan Wolf Eye)
    # =========================================================================
    (
        "fenrir_mane",
        "Fenrir Mane",
        {
            "O": "#294159",  # dark ice-slate outline
            "D": "#5E86A8",  # glacial shadow
            "M": "#9DC2DB",  # frost silver mid
            "L": "#D9EEFA",  # arctic white light
            "H": "#FFFFFF",  # pure snow glint
            "C": "#4EE3FF",  # ice rune accent
        },
        [
            "................",
            "...........OO...",
            "..........OLHO..",
            "........OOMLHO..",
            ".......OLHMLO...",
            ".....OOMLLMO....",
            "....OLHMLDOOO...",
            "...OMLLMDOLHO...",
            "..OOMCDDMMLO....",
            "..ODCCDMLLOO....",
            ".ODLCMDMLDHO....",
            ".ODMMMDMMLO.....",
            "..ODDDMMDO......",
            "...OODDOO.......",
            ".....OO.........",
            "................",
        ],
    ),
    (
        "fenrir_fang",
        "Fenrir Fang",
        {
            "O": "#243040",  # dark frost-navy outline
            "R": "#637E96",  # root gum shadow
            "D": "#8FAAC2",  # shaded bone
            "M": "#C8DFED",  # ivory mid
            "L": "#ECF8FF",  # bright ivory
            "H": "#FFFFFF",  # crisp specular
            "C": "#5CE6FF",  # frost-edge sheen
        },
        [
            "................",
            "........OOOO....",
            ".......ORRRMO...",
            "......ORRMLHMO..",
            "......ODMLHMLO..",
            ".......ODMLMLO..",
            ".......ODMLMO...",
            "......ODMLMO....",
            ".....ODMLCO.....",
            "....OMMLCO......",
            "...OMLLCO.......",
            "..OMLCCO........",
            "..OLCHO.........",
            ".OCHO...........",
            ".OOO............",
            "................",
        ],
    ),
    (
        "fenrir_claw",
        "Fenrir Claw",
        {
            "O": "#202E40",  # dark slate outline
            "K": "#445D78",  # wolf knuckle dark
            "S": "#6A8AA8",  # knuckle light
            "M": "#9CC4DE",  # claw mid
            "L": "#D6F2FF",  # ice claw light
            "C": "#57ECFF",  # razor frost tip
            "H": "#FFFFFF",  # white edge glint
        },
        [
            "................",
            "................",
            "........OOOOO...",
            "......OOKKKSSO..",
            ".....OKKSSKMMO..",
            "....OKSMMMLMHO..",
            "...OMMMLOOMLHO..",
            "..OMLHO.OMLCO...",
            ".OMLCO..OLCOOO..",
            ".OLCO..OCHO.MO..",
            ".OHO...OO..OLCO.",
            "..O........OCHO.",
            "...........OO...",
            "................",
            "................",
            "................",
        ],
    ),
    (
        "fenrir_eye",
        "Fenrir Eye",
        {
            "O": "#182C42",  # deep frost outline
            "D": "#34628A",  # crystalline outer ring
            "M": "#45A7D6",  # mid glacial blue
            "C": "#5AF0FF",  # glowing frost cyan iris
            "L": "#C4FDFF",  # pale frost glow
            "P": "#0E1A2B",  # wolf vertical slit pupil
            "H": "#FFFFFF",  # specular pixel
        },
        [
            "................",
            ".....OOOOOO.....",
            "...OODMMMMDOO...",
            "..ODMMCCCCMMDO..",
            ".ODMCCCLLCCCMDO.",
            ".OMCCLHPPCLCCMO.",
            ".OMCCLHPPCLCCMO.",
            ".OMCCCLPPCLCCMO.",
            ".OMCCCLPPCLCCMO.",
            ".OMCCCLPPCLCCMO.",
            ".ODMCCCLLCCCMDO.",
            "..ODMMCCCCMMDO..",
            "...OODMMMMDOO...",
            ".....OOOOOO.....",
            "................",
            "................",
        ],
    ),
    # =========================================================================
    # 2. SPIRIT HYDRA — Deep-Teal Bioluminescent Serpent (Scale, Frill, Horn, Soul Heart)
    # =========================================================================
    (
        "spirit_hydra_scale",
        "Hydra Scale",
        {
            "O": "#0E2629",  # abyss teal outline
            "D": "#1A4A4F",  # dark teal plate
            "M": "#297478",  # mid sea-teal
            "L": "#48A6A1",  # bevel highlight
            "C": "#4DFFE3",  # bioluminescent vein
            "H": "#D6FFF8",  # bright spirit spark
        },
        [
            "................",
            ".......OO.......",
            "......OLLO......",
            ".....OLLMLO.....",
            "....OLMCHMLO....",
            "...OLMMCCMMDO...",
            "..OLMMCCHMMMDO..",
            "..OMMCCHCCMMDO..",
            "..ODMMCCCMMMDO..",
            "..ODMMMCCMMMDO..",
            "...ODMMCCMMDO...",
            "....ODMCCMDO....",
            ".....ODCMDO.....",
            "......ODDO......",
            ".......OO.......",
            "................",
        ],
    ),
    (
        "spirit_hydra_frill",
        "Hydra Frill",
        {
            "O": "#0F2B2E",  # dark teal outline
            "D": "#1C5459",  # fin spine dark
            "M": "#328885",  # fin spine mid
            "L": "#5AD9C6",  # glowing web mid
            "C": "#96FFF0",  # glowing web edge
            "H": "#EBFFFC",  # crisp spark
        },
        [
            "................",
            "........OOO.....",
            ".......OCCHOO...",
            ".....OOCLLCCO...",
            "....OCLLMDCCO...",
            "...OCLMDDLLHO...",
            "..OCLMDLLCCOO...",
            "..OMDDLMMLLO....",
            "..OMDMLMDCCO....",
            "..ODMMDDLCO.....",
            "..ODMDMLMO......",
            "...ODDDMO.......",
            "....ODDO........",
            ".....OO.........",
            "................",
            "................",
        ],
    ),
    (
        "spirit_hydra_horn",
        "Hydra Horn",
        {
            "O": "#122629",  # dark pine outline
            "D": "#244D52",  # dark horn base
            "M": "#3E7A7A",  # jade horn mid
            "L": "#7CBAB2",  # pale bone-jade
            "C": "#62FFE6",  # glowing spirit tip
            "H": "#E3FFFA",  # bright tip shine
        },
        [
            "................",
            "...........OO...",
            "..........OCHO..",
            ".....OO...OCLO..",
            "....OCHO.OLMO...",
            "....OCLO.OLMO...",
            ".....OLMOLMO....",
            ".....OOMLMO.....",
            "......OMLMO.....",
            ".....OMLDO......",
            "....OMLDO.......",
            "...OMMDO........",
            "..ODMDDO........",
            "..ODDDO.........",
            "...OOO..........",
            "................",
        ],
    ),
    (
        "spirit_hydra_heart",
        "Hydra Heart",
        {
            "O": "#0D242B",  # dark abyss outline
            "D": "#1A4F5C",  # outer crystal teal
            "M": "#2B919E",  # bright ocean teal
            "C": "#59F5FF",  # radiant spirit aura
            "L": "#C2FFFF",  # inner cyan glow
            "H": "#FFFFFF",  # core star center
        },
        [
            "................",
            ".......OO.......",
            "......OLLO......",
            "....OODCCDOO....",
            "...ODMMCCMMDO...",
            "..ODMCCLLCCMDO..",
            "..OMCCLHHLCCMO..",
            ".OOMCLHHHHLCMOO.",
            "..OMCCLHHLCCMO..",
            "..ODMCCLLCCMDO..",
            "...ODMMCCMMDO...",
            "....OODCCDOO....",
            ".....OOMMOO.....",
            "......ODDO......",
            ".......OO.......",
            "................",
        ],
    ),
    # =========================================================================
    # 3. JORMUNGANDR — World Serpent (Obsidian-Violet Scale, Cobra Hood Crest, Venom Fang, Abyssal Eye)
    # =========================================================================
    (
        "jormungandr_scale",
        "Jormungandr Scale",
        {
            "O": "#150E24",  # void outline
            "D": "#2D2047",  # dark obsidian-purple
            "M": "#4C3775",  # indigo plate
            "L": "#775DA8",  # beveled edge
            "V": "#C866FF",  # glowing violet rune
            "H": "#F2D6FF",  # rune spark
        },
        [
            "................",
            "....OOOOOOOO....",
            "...OLLLLLLLLO...",
            "..OLMMMMMMMMDO..",
            "..OLMMMVVMMMDO..",
            "..OMMMVHMVMMDO..",
            "..OMMVMMMVMDDO..",
            "..OMMVHVVVMDDO..",
            "..OMMMVVMMMDDO..",
            "..ODMMMVVMMDDO..",
            "..ODMMMMMMMMDO..",
            "...ODDDDDDDDO...",
            "....ODDDDDDO....",
            ".....OODDOO.....",
            ".......OO.......",
            "................",
        ],
    ),
    (
        "jormungandr_hood_crest",
        "Jormungandr Hood",
        {
            "O": "#170C26",  # void outline
            "D": "#341D54",  # dark hood purple
            "M": "#5B348C",  # mid royal purple
            "L": "#8B5AC4",  # hood rib highlight
            "V": "#E352FF",  # neon magenta sigil
            "H": "#FFD1FC",  # highlight pixel
        },
        [
            "................",
            "......OOOO......",
            "....OOMLLMOO....",
            "...OMMVHHVMMO...",
            "..OMVMDLLDMVMO..",
            "..OMVMMLMMVMDO..",
            "..OMVMDLLDMVDO..",
            "..ODMVMMMMVMDO..",
            "...ODMVLLVMDO...",
            "....ODMMMMDO....",
            ".....ODLLDO.....",
            ".....ODMMDO.....",
            "......ODDO......",
            "......ODDO......",
            ".......OO.......",
            "................",
        ],
    ),
    (
        "jormungandr_fang",
        "Jormungandr Fang",
        {
            "O": "#22182E",  # dark purple-gray outline
            "D": "#6E6280",  # bone shadow
            "M": "#B0A4C4",  # bone mid
            "L": "#E8E0F2",  # pale ivory
            "H": "#FFFFFF",  # sharp specular
            "V": "#B836FF",  # glowing purple venom
            "G": "#F0A8FF",  # venom shine
        },
        [
            "................",
            "........OOOO....",
            ".......ODMMMO...",
            "......ODMLHMO...",
            ".......ODMLHO...",
            ".......ODMLMO...",
            "......ODMLMO....",
            ".....ODMLMO.....",
            "....OMMLDO......",
            "...OMLVVO.......",
            "..OMLVGVO.......",
            "..OVVVOO........",
            "...OO..OO.......",
            "......OVGO......",
            "......OVVO......",
            ".......OO.......",
        ],
    ),
    (
        "jormungandr_eye",
        "Jormungandr Eye",
        {
            "O": "#180C21",  # obsidian outline
            "R": "#7A1C4E",  # deep abyssal magenta rim
            "M": "#D93649",  # crimson sclera
            "A": "#FF9A36",  # fiery amber iris
            "H": "#FFF0AD",  # golden highlight
            "P": "#12071A",  # razor vertical slit pupil
        },
        [
            "................",
            "................",
            ".....OOOOOO.....",
            "...OORRRRRROO...",
            "..ORMMAAAAMMRO..",
            ".ORMAAHPPAAAMRO.",
            ".ORMAAHPPAAAMRO.",
            ".ORMAAAPPAAAMRO.",
            ".ORMAAAPPAAAMRO.",
            ".ORMAAAPPAAAMRO.",
            "..ORMMAAAAMMRO..",
            "...OORRRRRROO...",
            ".....OOOOOO.....",
            "................",
            "................",
            "................",
        ],
    ),
    # =========================================================================
    # 4. LEVIATHAN — Abyssal Sea Dragon (Sapphire Scale, Hydro Fin, Amber-Cyan Gill Crest, Tide Heart)
    # =========================================================================
    (
        "leviathan_scale",
        "Leviathan Scale",
        {
            "O": "#0A1B38",  # deep trench outline
            "D": "#163B70",  # dark navy scale
            "M": "#2664AD",  # royal cobalt mid
            "L": "#479CE6",  # azure upper ridge
            "C": "#6BEDFF",  # glowing sea-cyan edge
            "H": "#EBFFFF",  # water glint
        },
        [
            "................",
            "....OOOOOOOO....",
            "...OLLLLLLLLO...",
            "..OLMMMMMMMMDO..",
            ".OLMMCCCHCCMMDO.",
            ".OMMCHMMMMMCMDO.",
            ".OMMMMMMMMMMMDO.",
            "..ODMMMMMMMMDO..",
            "..ODMMCCCCMMDO..",
            "...ODMMMMMMDO...",
            "....ODDDDDDO....",
            ".....ODCCDO.....",
            "......ODDO......",
            ".......OO.......",
            "................",
            "................",
        ],
    ),
    (
        "leviathan_fin",
        "Leviathan Fin",
        {
            "O": "#0B1F3D",  # deep ocean outline
            "D": "#184780",  # bone ray dark
            "M": "#2B77C2",  # ray mid blue
            "C": "#42C4F5",  # hydro web cyan
            "L": "#94F0FF",  # foam highlight
            "H": "#FFFFFF",  # specular tip
        },
        [
            "................",
            "...........OO...",
            ".........OOHLO..",
            ".......OOMCCLO..",
            ".....OOMMDCCLO..",
            "....OMMDDCCCLO..",
            "...OMMDMCCCLHO..",
            "..OMDDMCCCLCO...",
            "..ODDMCCCLCO....",
            "..ODDMCCMLO.....",
            "..ODMDMMLO......",
            "...ODDDMO.......",
            "....ODDO........",
            ".....OO.........",
            "................",
            "................",
        ],
    ),
    (
        "leviathan_gill_crest",
        "Leviathan Gill",
        {
            "O": "#0D1D36",  # trench outline
            "D": "#1D426B",  # deep ridge steel-blue
            "M": "#3573A6",  # azure armor
            "C": "#58D4F0",  # aqua crest edge
            "A": "#FF9833",  # bioluminescent amber gill
            "H": "#FFE680",  # bright gold glow
        },
        [
            "................",
            "........OOOO....",
            "......OOCCCCO...",
            ".....OCMMMDCO...",
            "....OCMDHAAAO...",
            "...OCMDDMMMDO...",
            "..OCMDDHAAAMO...",
            "..OMDDDMMMMDO...",
            "..OMDDHAAAMDO...",
            "..ODDDMMMMDO....",
            "...ODDDDDDO.....",
            "....OODDOO......",
            "......OO........",
            "................",
            "................",
            "................",
        ],
    ),
    (
        "leviathan_heart",
        "Leviathan Heart",
        {
            "O": "#091833",  # abyss outline
            "D": "#143D78",  # deep sapphire shell
            "M": "#2476D4",  # ocean mid blue
            "C": "#40E6FF",  # glowing tide swirl
            "L": "#B5FAFF",  # bright aqua foam
            "H": "#FFFFFF",  # pearl center shine
        },
        [
            "................",
            ".....OOOOOO.....",
            "...OODMMMMDOO...",
            "..ODMMCCCCMMDO..",
            ".ODMCCCLLCCCMDO.",
            ".OMCCLLHHCLCCMO.",
            ".OMCCLHCCLHCCMO.",
            ".OMCCCLHHCLCCMO.",
            ".OMCCMMLLCMCCMO.",
            ".ODMMMCCCCMMMDO.",
            "..ODMMMMMMMMDO..",
            "...OODDDDDDOO...",
            ".....OOOOOO.....",
            "................",
            "................",
            "................",
        ],
    ),
    # =========================================================================
    # 5. CINDER DRAGON — Volcanic Obsidian & Magma Dragon (Scale, Wing Membrane, Horn, Magma Heart)
    # =========================================================================
    (
        "cinder_dragon_scale",
        "Cinder Scale",
        {
            "O": "#1A1114",  # blackstone outline
            "D": "#33252A",  # dark obsidian plate
            "M": "#57434A",  # ash bevel
            "R": "#D6361C",  # molten crack red
            "A": "#FF841C",  # magma orange
            "H": "#FFE65C",  # incandescent yellow
        },
        [
            "................",
            "......OOOO......",
            "....OOMMMMO.....",
            "...OMMDDRAMMO...",
            "..OMDDDRHADMMO..",
            "..ODDMRADDDMDO..",
            "..ODDRHADDMDD0..".replace("0", "O"),
            "..ODDRADDRADDO..",
            "..ODDDRAHAADDO..",
            "...ODDDRADDDO...",
            "....ODDRADDO....",
            ".....ODRDDO.....",
            "......ODDO......",
            ".......OO.......",
            "................",
            "................",
        ],
    ),
    (
        "cinder_dragon_wing_membrane",
        "Cinder Wing",
        {
            "O": "#1F1212",  # dark ash outline
            "D": "#3E2E30",  # wing bone charcoal
            "B": "#665054",  # wing bone highlight
            "R": "#8F2618",  # scorched crimson web
            "A": "#E35A1B",  # fiery orange web
            "G": "#FFA82B",  # bright ember gold
            "H": "#FFF07A",  # hot fire glint
        },
        [
            "................",
            "...........OOO..",
            "........OOBBDO..",
            "......OOBDGAAO..",
            "....OOBDHGAAAO..",
            "...OBDDGAARRAO..",
            "..OBDDGAARRRRO..",
            "..OBDGGAAARRO...",
            "..ODDGAARRDRO...",
            "..ODGARRRO.RO...",
            "..ODRROO...OO...",
            "..ODOO..........",
            "...O............",
            "................",
            "................",
            "................",
        ],
    ),
    (
        "cinder_dragon_horn",
        "Cinder Horn",
        {
            "O": "#1A1214",  # charcoal outline
            "D": "#36282C",  # obsidian horn
            "M": "#5E4B50",  # mid volcanic stone
            "L": "#8A767B",  # ridge highlight
            "A": "#F05818",  # glowing magma ring
            "H": "#FFCC45",  # bright ember groove
        },
        [
            "................",
            ".........OOO....",
            "........OLLO....",
            ".........OMLO...",
            ".........OAHMO..",
            "........OMMLMO..",
            ".......OAHMDDO..",
            "......OMMMDDO...",
            ".....OAHMDDO....",
            "....OMMMDDO.....",
            "...OAHMDDO......",
            "..ODMMDDO.......",
            "..ODDDDO........",
            "..ODDDO.........",
            "...OOO..........",
            "................",
        ],
    ),
    (
        "cinder_dragon_heart",
        "Cinder Heart",
        {
            "O": "#1F1012",  # obsidian outline
            "D": "#422426",  # dark volcanic husk
            "R": "#B82414",  # crimson lava
            "A": "#FF6A1A",  # bright magma
            "G": "#FFD040",  # molten gold
            "H": "#FFFAD1",  # white-hot core
        },
        [
            "................",
            ".....OO..OO.....",
            "...OODROORDOO...",
            "..ODRRAGGAARDO..",
            ".ODRAGHGGHGARDO.",
            ".ODRAGHHHHGARDO.",
            ".OORAGHGGHGAROO.",
            "..ODRRAGGAGRDO..",
            "...ODRRAAARDO...",
            "....ODRRRADO....",
            ".....ODRRDO.....",
            "......ODDO......",
            ".......OO.......",
            "................",
            "................",
            "................",
        ],
    ),
    # =========================================================================
    # 6. CERBERUS — Hellhound (Charred Hide, Iron-Collared Shoulder Horn, Flame Tail Ember, Triple Heart)
    # =========================================================================
    (
        "cerberus_hide",
        "Cerberus Hide",
        {
            "O": "#1C1116",  # soot outline
            "D": "#3D2028",  # charred dark hide
            "M": "#6E3136",  # infernal crimson-brown
            "L": "#A34E45",  # warm leather highlight
            "A": "#FF7A24",  # scorched ember seam
            "H": "#FFD659",  # ember spark
        },
        [
            "................",
            "....OOO..OOO....",
            "...OLMOOOOLLO...",
            "..OLMMMMMMMMDO..",
            "...OMMLMMMLMDO..",
            "...OMMMHAMMMDO..",
            "...OMMMAMMMMDO..",
            "..OLMMAMMMMLMDO.",
            "..OMMMAMMMMMMDO.",
            "..ODMMMAMMMMDO..",
            "...ODMMMMMMDO...",
            "..ODMDDOODMDDO..",
            "..ODDO....ODDO..",
            "...OO......OO...",
            "................",
            "................",
        ],
    ),
    (
        "cerberus_shoulder_horn",
        "Cerberus Horn",
        {
            "O": "#1A1014",  # dark outline
            "I": "#464A57",  # dark iron collar
            "S": "#828A9E",  # iron collar shine
            "D": "#4A2229",  # dark crimson horn
            "M": "#9C4246",  # hellhound bone-red
            "L": "#DEC0B8",  # pale bone tip
            "H": "#FFF0EB",  # crisp white tip
        },
        [
            "................",
            "........OOO.....",
            ".......OLHLO....",
            "........OMLHO...",
            "........ODMLO...",
            "........ODMLO...",
            ".......ODMMO....",
            "......ODMMO.....",
            "....OOISSIO.....",
            "...OISSSSIO.....",
            "..OISIIISIO.....",
            "..ODDDDIIO......",
            "..ODDDDDO.......",
            "...OOOOO........",
            "................",
            "................",
        ],
    ),
    (
        "cerberus_tail_ember",
        "Cerberus Tail",
        {
            "O": "#1E1318",  # dark soot outline
            "D": "#452A32",  # tail dark
            "M": "#754A54",  # tail ridge highlight
            "R": "#D92A1C",  # hellfire red
            "A": "#FF7E1F",  # bright orange flame
            "H": "#FFEE55",  # yellow flame core
        },
        [
            "................",
            "..........OO....",
            ".........ORAO...",
            "........ORHAO...",
            ".......ORAHHAO..",
            ".......ORAHRAO..",
            "........ORRAO...",
            "........OMRRO...",
            ".......OMDDO....",
            ".....OOMDDO.....",
            "...OOMMDDO......",
            "..OMMDDOO.......",
            "..OMDDO.........",
            "..ODDO..........",
            "...OO...........",
            "................",
        ],
    ),
    (
        "cerberus_heart",
        "Cerberus Heart",
        {
            "O": "#1C0C16",  # void outline
            "D": "#3E1C2E",  # dark obsidian frame
            "R": "#A61B3C",  # hell-crimson crystal
            "A": "#F24938",  # bright ruby-orange
            "G": "#FFB43B",  # hot amber highlight
            "H": "#FFF2B8",  # specular spark
        },
        [
            "................",
            "......OOOO......",
            ".....ORGGRO.....",
            "....ORAHGARO....",
            "....ORAAARRO....",
            "....ODRRRRDO....",
            "..OOODDDDDDOOO..",
            ".ORGGRODDORGGRO.",
            ".ORAHGADDORAHGO.",
            ".ORAAARROORAAAO.",
            "..ODRRRDODRRDO..",
            "...ODDDDDDDDO...",
            ".....OODDOO.....",
            ".......OO.......",
            "................",
            "................",
        ],
    ),
    # =========================================================================
    # 7. NIGHTMARE KNIGHT — Abyssal Dark-Steel & Blood-Crimson Knight (Shard, Cape, Plume, Heart)
    # =========================================================================
    (
        "nightmare_armor_shard",
        "Nightmare Shard",
        {
            "O": "#14111A",  # pitch outline
            "D": "#2C2938",  # dark abyssal steel
            "M": "#4C485E",  # gunmetal plate
            "L": "#7E7996",  # metallic bevel
            "R": "#E61E3C",  # glowing crimson slash rune
            "H": "#FF8093",  # rune spark
        },
        [
            "................",
            ".....OOOOOO.....",
            "....OLLLLMLO....",
            "...OLMMMMMMDO...",
            "..OLMMMMHRMMDO..",
            "..OMMMMRHRMDDO..",
            "..OMMMRHMMMDDO..",
            "..OMMRHMMMMDDO..",
            "..ODMRMMMMMDDO..",
            "...ODMMMMMDDO...",
            "....ODMMMDDO....",
            "....ODDDDDO.....",
            ".....ODDDO......",
            "......OOO.......",
            "................",
            "................",
        ],
    ),
    (
        "nightmare_crimson_cape",
        "Nightmare Cape",
        {
            "O": "#240A10",  # dark burgundy outline
            "D": "#59101E",  # deep blood shadow
            "M": "#9E1B30",  # crimson fabric
            "L": "#DB2C46",  # bright scarlet fold
            "S": "#787E91",  # iron clasp
            "G": "#E6AD4C",  # gold trim edge
        },
        [
            "................",
            ".....OOOOOO.....",
            "....OSGGGGSO....",
            "....OOMMMMOO....",
            "...OLLMMLMMLO...",
            "...OLMMDMMLMO...",
            "..OLLMDDMMLMDO..",
            "..OLMMDDMMLMDO..",
            "..OMMMDDMMDMDO..",
            "..OMMDDDMMDMDO..",
            "..ODMDODDDMDDO..",
            "..ODMO.ODOMDDO..",
            "..ODO..OO..ODO..",
            "...O........O...",
            "................",
            "................",
        ],
    ),
    (
        "nightmare_wing_plume",
        "Nightmare Plume",
        {
            "O": "#140A14",  # black-violet outline
            "D": "#2E1624",  # dark obsidian plume
            "M": "#75172D",  # deep crimson barb
            "R": "#D62845",  # bright scarlet edge
            "H": "#FF6E80",  # glowing crimson tip
            "S": "#A8A0B8",  # pale quill shaft
        },
        [
            "................",
            "..........OOO...",
            "........OORHRO..",
            ".......ORMHRHO..",
            "......ODMRHRMO..",
            ".....ODMSRMRMO..",
            "....ODMSMRMDO...",
            "....OMSMDMDO....",
            "...OMSMDDO......",
            "...ODSDDO.......",
            "..OOSDO.........",
            "..OSO...........",
            ".OSO............",
            ".OO.............",
            "................",
            "................",
        ],
    ),
    (
        "nightmare_heart",
        "Nightmare Heart",
        {
            "O": "#140A1C",  # obsidian outline
            "I": "#3E384F",  # dark knight iron mount
            "V": "#6D1B80",  # deep void violet
            "M": "#C82CE6",  # glowing magenta crystal
            "R": "#FF3B6B",  # blood-crimson core
            "H": "#FFD6F2",  # specular crystal glint
        },
        [
            "................",
            ".......OO.......",
            "......OIIO......",
            ".....OIVVIO.....",
            "....OIVMMVIO....",
            "...OIVMHHMVIO...",
            "..OIVMHRRMVMIO..",
            "..OIVMRRRMVMIO..",
            "..OIVMRRRMVMIO..",
            "...OIVMMMMVIO...",
            "....OIVVVVIO....",
            ".....OIVVIO.....",
            "......OIIO......",
            ".......OO.......",
            "................",
            "................",
        ],
    ),
]


def render_sprite(item_id, palette, grid):
    assert len(grid) == 16, f"{item_id}: expected 16 rows, got {len(grid)}"
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y, row in enumerate(grid):
        assert len(row) == 16, f"{item_id} row {y}: expected 16 cols, got {len(row)}"
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            assert ch in palette, f"{item_id}: unknown color char '{ch}' at ({x},{y})"
            px[x, y] = rgba(palette[ch])
    return img


def main():
    os.makedirs(TEX_DIR, exist_ok=True)
    os.makedirs(MOD_DIR, exist_ok=True)
    os.makedirs(os.path.dirname(SHEET_OUT), exist_ok=True)

    # Render contact sheet with authentic Minecraft GUI inventory slot styling!
    cols = 4
    rows = 7
    scale = 6  # 16x6 = 96px per sprite
    slot_pad = 12
    cell_w = 16 * scale + slot_pad * 2
    cell_h = 16 * scale + slot_pad * 2 + 22
    sheet = Image.new("RGBA", (cols * cell_w + 16, rows * cell_h + 16), (198, 198, 198, 255))
    draw = ImageDraw.Draw(sheet)

    for idx, (item_id, label, palette, grid) in enumerate(SPRITES):
        img = render_sprite(item_id, palette, grid)
        tex_path = os.path.join(TEX_DIR, f"{item_id}.png")
        img.save(tex_path)

        # Ensure standard flat minecraft:item/generated model JSON exists
        model_path = os.path.join(MOD_DIR, f"{item_id}.json")
        with open(model_path, "w", encoding="utf-8") as f:
            json.dump(
                {
                    "parent": "minecraft:item/generated",
                    "textures": {"layer0": f"abyssalrpg:item/{item_id}"},
                },
                f,
                indent=2,
            )

        # Draw onto Minecraft-slot preview sheet
        r = idx // cols
        c = idx % cols
        ox = 8 + c * cell_w
        oy = 8 + r * cell_h
        # Authentic Minecraft slot bevel: dark top/left (#373737), white bottom/right (#FFFFFF), fill (#8B8B8B)
        sx0, sy0 = ox + 4, oy + 4
        sx1, sy1 = ox + cell_w - 4, oy + cell_w - 4
        draw.rectangle([sx0, sy0, sx1, sy1], fill=(139, 139, 139, 255))
        draw.line([(sx0, sy0), (sx1 - 1, sy0)], fill=(55, 55, 55, 255), width=3)
        draw.line([(sx0, sy0), (sx0, sy1 - 1)], fill=(55, 55, 55, 255), width=3)
        draw.line([(sx0 + 1, sy1), (sx1, sy1)], fill=(255, 255, 255, 255), width=3)
        draw.line([(sx1, sy0 + 1), (sx1, sy1)], fill=(255, 255, 255, 255), width=3)

        zoomed = img.resize((16 * scale, 16 * scale), Image.Resampling.NEAREST)
        sheet.alpha_composite(zoomed, (ox + slot_pad, oy + slot_pad))
        draw.text((ox + 6, oy + cell_w + 2), label, fill=(25, 25, 25, 255))

    sheet.save(SHEET_OUT)
    print(f"Generated {len(SPRITES)} authentic 16x16 Minecraft boss drop sprites!")
    print(f"Preview sheet: {SHEET_OUT}")


if __name__ == "__main__":
    main()
