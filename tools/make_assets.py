"""Regenerate the original Mittens assets with Pillow and ffmpeg."""
import json
import math
import random
import struct
import subprocess
import tempfile
import wave
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/mittens"
DATA = ROOT / "src/main/resources/data/mittens"
GINGER = "#d49a62"
STRIPE = "#ac6d43"
CREAM = "#f3dec1"
SHADOW = "#bd8665"
INK = "#24251d"
IRIS = "#666746"
NOSE = "#b47069"


def png(image, name):
    path = ASSETS / "textures" / name
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


def json_file(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def portrait(blink):
    image = Image.new("RGBA", (64, 64), "#25201e")
    d = ImageDraw.Draw(image)
    d.rectangle((2, 2, 61, 61), fill="#302523", outline="#745344")
    d.polygon([(3, 32), (18, 19), (36, 34), (52, 18), (60, 25), (60, 60), (3, 60)], fill="#3c2c27")
    d.ellipse((18, 43, 46, 61), fill=GINGER)
    d.ellipse((23, 45, 41, 61), fill=CREAM)
    for points in ([(13, 30), (11, 6), (17, 7), (29, 21)],
                   [(51, 30), (53, 6), (47, 7), (35, 21)]):
        d.polygon(points, fill=GINGER, outline=SHADOW)
    d.polygon([(15, 23), (14, 9), (24, 19)], fill="#d58d83")
    d.polygon([(49, 23), (50, 9), (40, 19)], fill="#d58d83")
    d.polygon([(11, 26), (18, 20), (24, 17), (30, 18), (32, 16), (39, 18), (46, 20),
               (53, 27), (54, 38), (49, 46), (39, 51), (25, 51), (15, 46), (10, 38)], fill=GINGER)
    d.polygon([(10, 35), (17, 29), (24, 29), (32, 35), (40, 29), (47, 29), (54, 35),
               (51, 42), (46, 47), (37, 51), (27, 51), (18, 47), (13, 42)], fill=CREAM)
    d.polygon([(28, 19), (30, 28), (32, 25), (31, 19)], fill=STRIPE)
    d.polygon([(36, 19), (35, 27), (33, 25), (34, 19)], fill=STRIPE)
    d.line([(18, 23), (22, 24), (25, 28)], fill=STRIPE, width=2)
    d.line([(46, 23), (42, 24), (39, 28)], fill=STRIPE, width=2)
    for eye in (21, 43):
        if blink:
            d.arc((eye - 7, 29, eye + 6, 42), 8, 166, fill=INK, width=2)
        else:
            d.ellipse((eye - 7, 28, eye + 7, 43), fill=INK)
            d.ellipse((eye - 6, 29, eye + 6, 42), fill=IRIS)
            d.ellipse((eye - 4, 29, eye + 4, 41), fill="#191914")
            d.rectangle((eye + 1, 31, eye + 2, 32), fill="#fff5e0")
    d.ellipse((24, 41, 40, 49), fill="#faecd7")
    d.polygon([(29, 40), (35, 40), (36, 42), (32, 45), (28, 42)], fill=NOSE)
    d.line([(32, 44), (32, 46), (28, 47)], fill="#8f6359")
    d.line([(32, 46), (36, 47)], fill="#8f6359")
    d.point([(19, 44), (22, 44), (42, 44), (45, 44)], fill=SHADOW)
    return image


def cuboid(draw, origin, width, height, depth, shade, front):
    u, v = origin
    draw.rectangle((u + depth, v, u + depth + 2 * width - 1, v + depth - 1), fill=shade)
    draw.rectangle((u, v + depth, u + 2 * (width + depth) - 1, v + depth + height - 1), fill=shade)
    draw.rectangle((u + depth, v + depth, u + depth + width - 1, v + depth + height - 1), fill=front)


def kitten(blink):
    image = Image.new("RGBA", (64, 64))
    d = ImageDraw.Draw(image)
    cuboid(d, (0, 0), 12, 9, 8, GINGER, GINGER)
    for x in (4, 10, 12, 15, 24, 28, 34):
        d.line((x, 2 if 8 <= x < 32 else 9, x, 11), fill=STRIPE)
    d.polygon([(8, 12), (10, 10), (13, 10), (14, 12), (16, 10), (18, 10),
               (19, 12), (19, 16), (8, 16)], fill=CREAM)
    d.line((13, 8, 14, 10), fill=STRIPE)
    d.line((15, 8, 15, 10), fill=STRIPE)
    for x in (10, 17):
        if blink:
            d.line((x - 1, 12, x + 1, 12), fill=INK)
        else:
            d.ellipse((x - 2, 10, x + 1, 14), fill=INK)
            d.ellipse((x - 2, 11, x, 14), fill=IRIS)
            d.line((x, 11, x, 13), fill=INK)
            d.point((x, 11), fill="#fff5e0")
    d.rectangle((13, 14, 14, 14), fill=NOSE)
    d.point((13, 15), fill=NOSE)
    d.line((12, 16, 15, 16), fill="#a38273")
    cuboid(d, (0, 19), 4, 5, 2, GINGER, SHADOW)
    d.rectangle((3, 22, 4, 24), fill="#d58d83")
    cuboid(d, (0, 29), 8, 8, 10, GINGER, CREAM)
    for x in (1, 4, 18, 25, 29, 34):
        d.line((x, 40, x, 44), fill=STRIPE)
    d.line((10, 40, 17, 40), fill=GINGER)
    cuboid(d, (40, 0), 3, 5, 4, GINGER, CREAM)
    cuboid(d, (40, 11), 4, 4, 5, GINGER, CREAM)
    cuboid(d, (40, 23), 2, 2, 8, GINGER, STRIPE)
    for x in (41, 44, 49, 54, 57):
        d.line((x, 32, x, 33), fill=STRIPE)
    return image


# Silhouettes are drawn on a 16 px grid, in pawn-to-king order.
PIECE_SHAPES = [
    [(2, 14), (2, 12), (5, 11), (6, 9), (4, 8), (4, 5), (6, 3), (9, 3),
     (11, 5), (11, 8), (9, 9), (10, 11), (13, 12), (13, 14)],
    [(2, 14), (2, 12), (5, 11), (6, 8), (3, 9), (1, 7), (5, 3), (5, 1),
     (9, 2), (12, 4), (13, 8), (12, 11), (14, 12), (14, 14)],
    [(2, 14), (2, 12), (5, 11), (6, 8), (4, 7), (4, 5), (8, 1), (12, 5),
     (12, 7), (10, 8), (11, 11), (14, 12), (14, 14)],
    [(2, 14), (2, 12), (4, 11), (4, 7), (2, 5), (2, 2), (4, 2), (4, 4),
     (6, 4), (6, 2), (9, 2), (9, 4), (11, 4), (11, 2), (13, 2), (13, 5),
     (11, 7), (11, 11), (13, 12), (13, 14)],
    [(2, 14), (2, 12), (4, 11), (2, 5), (1, 2), (4, 3), (6, 6), (7, 1),
     (9, 1), (10, 6), (12, 3), (15, 2), (14, 5), (12, 11), (14, 12), (14, 14)],
    [(2, 14), (2, 12), (4, 11), (4, 9), (2, 6), (3, 5), (7, 6), (7, 4),
     (5, 4), (5, 2), (7, 2), (7, 0), (9, 0), (9, 2), (11, 2), (11, 4),
     (9, 4), (9, 6), (13, 5), (14, 6), (12, 9), (12, 11), (14, 12), (14, 14)],
]


def piece(shape, dark):
    image = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(image)
    outline, fill, detail = ("#1e181a", "#40343a", "#a58b83") if dark else ("#342720", "#fbebc4", "#ae8162")
    d.polygon(shape, fill=fill, outline=outline)
    d.line((4, 12, 11, 12), fill=detail)
    if shape is PIECE_SHAPES[1]:
        d.point((6, 5), fill=outline)
    if shape is PIECE_SHAPES[2]:
        d.line((8, 6, 10, 4), fill=outline)
    return image


def wood(pattern):
    image = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(image)
    rng = random.Random(217 + len(pattern))
    for y in range(16):
        for x in range(16):
            if pattern == "top":
                base = (189, 145, 96) if ((x // 2) + (y // 2)) % 2 == 0 else (112, 71, 50)
            else:
                base = (109, 67, 47) if y % 5 == 0 else (138, 90, 62)
            change = rng.randint(-7, 7)
            d.point((x, y), fill=tuple(tone + change for tone in base))
    return image


def sound(name, components, duration):
    rate = 22050
    samples = []
    rng = random.Random(name)
    for index in range(round(rate * duration)):
        t = index / rate
        value = 0.0
        for start, pitch, strength, decay in components:
            if t >= start:
                age = t - start
                value += strength * math.exp(-decay * age) * min(1.0, age * 1600) * (
                    0.78 * math.sin(math.tau * pitch * age) + 0.22 * rng.uniform(-1, 1))
        samples.append(round(32767 * max(-1, min(1, value))))
    path = ASSETS / "sounds" / f"{name}.ogg"
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as folder:
        wav = str(Path(folder) / "sound.wav")
        with wave.open(wav, "wb") as track:
            track.setparams((1, 2, rate, 0, "NONE", "not compressed"))
            track.writeframes(struct.pack(f"<{len(samples)}h", *samples))
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", wav, "-c:a", "libvorbis", str(path)], check=True)


def resources():
    png(portrait(False), "gui/portrait.png")
    png(portrait(True), "gui/portrait_blink.png")
    png(kitten(False), "entity/mittens.png")
    png(kitten(True), "entity/mittens_blink.png")
    atlas = Image.new("RGBA", (96, 32))
    for index, shape in enumerate(PIECE_SHAPES):
        for side in range(2):
            atlas.paste(piece(shape, bool(side)), (index * 16, side * 16))
    png(atlas, "gui/pieces.png")
    png(piece(PIECE_SHAPES[0], True), "item/wooden_pawn.png")
    png(wood("top"), "block/chess_table_top.png")
    png(wood("side"), "block/chess_table_side.png")
    json_file(ASSETS / "blockstates/chess_table.json", {"variants": {"": {"model": "mittens:block/chess_table"}}})
    json_file(ASSETS / "models/block/chess_table.json", {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {"top": "mittens:block/chess_table_top", "side": "mittens:block/chess_table_side",
                     "bottom": "minecraft:block/oak_planks"}})
    json_file(ASSETS / "models/item/chess_table.json", {"parent": "mittens:block/chess_table"})
    json_file(ASSETS / "models/item/wooden_pawn.json", {
        "parent": "minecraft:item/generated", "textures": {"layer0": "mittens:item/wooden_pawn"}})
    json_file(DATA / "recipe/chess_table.json", {
        "type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["OD", "DO"],
        "key": {"O": {"item": "minecraft:oak_planks"}, "D": {"item": "minecraft:dark_oak_planks"}},
        "result": {"id": "mittens:chess_table", "count": 1}})
    json_file(DATA / "loot_table/blocks/chess_table.json", {
        "type": "minecraft:block",
        "pools": [{"rolls": 1, "conditions": [{"condition": "minecraft:survives_explosion"}],
                   "entries": [{"type": "minecraft:item", "name": "mittens:chess_table"}]}]})
    json_file(DATA / "advancement/recipes/chess_table.json", {
        "parent": "minecraft:recipes/root",
        "criteria": {"wood": {"trigger": "minecraft:inventory_changed",
                              "conditions": {"items": [{"items": "minecraft:dark_oak_planks"}]}}},
        "rewards": {"recipes": ["mittens:chess_table"]}})
    json_file(ASSETS / "lang/en_us.json", {
        "entity.mittens.mittens": "Mittens", "block.mittens.chess_table": "Chess Table",
        "item.mittens.wooden_pawn": "Wooden Pawn", "subtitles.mittens.piece": "Chess piece placed",
        "subtitles.mittens.clock": "Chess clock ticks"})
    json_file(ASSETS / "sounds.json", {name: {"subtitle": f"subtitles.mittens.{name}", "sounds": [f"mittens:{name}"]}
                                      for name in ("clock", "piece")})
    sound("piece", [(0, 188, 0.26, 34), (0, 497, 0.16, 24), (0.03, 286, 0.085, 29)], 0.23)
    sound("clock", [(i * 0.44, 450 + 125 * (i % 2), 0.23, 51) for i in range(6)], 2.45)


def marketing():
    release = ROOT / "curseforge"
    release.mkdir(exist_ok=True)
    portrait(False).resize((256, 256), Image.Resampling.NEAREST).save(release / "icon.png")
    image = Image.new("RGB", (640, 360), "#25201e")
    d = ImageDraw.Draw(image)
    for y in range(0, 360, 40):
        for x in range(0, 640, 40):
            d.rectangle((x, y, x + 39, y + 39), fill=("#2d2320", "#302621")[(x // 40 + y // 40) % 2])
    image.paste(portrait(False).resize((224, 224), Image.Resampling.NEAREST), (376, 67))
    d.rectangle((21, 22, 618, 337), outline="#85664c", width=2)
    try:
        title = ImageFont.truetype("DejaVuSerif-Bold.ttf", 56)
        subtitle = ImageFont.truetype("DejaVuSans.ttf", 18)
    except OSError:
        title = ImageFont.load_default(size=52)
        subtitle = ImageFont.load_default(size=18)
    d.text((43, 130), "MITTENS", fill="#f3dec1", font=title)
    d.text((48, 214), "YOU ARE BEING OUTPLAYED", fill="#d6aa82", font=subtitle)
    image.save(release / "banner.png")


if __name__ == "__main__":
    resources()
    marketing()
