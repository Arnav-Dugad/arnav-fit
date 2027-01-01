"""Draws the logo for Android: launcher icon, themed icon and the animated opening.

Run from the repo root after changing the line in Logo.kt: python scripts/logo.py   (needs shapely)
An optional folder name also writes a preview picture there (needs Pillow).
"""
import math
import pathlib
import re
import sys

from shapely import LineString, minimum_bounding_circle, minimum_bounding_radius
from shapely.affinity import scale, translate
from shapely.ops import substring

DESIGN = pathlib.Path("core/designsystem/src/main/java/com/arnavdugad/fit/core/designsystem")
RES = pathlib.Path("app/src/main/res")
GRID = 108
# Android promises to show a circle with a radius of 33. A little air inside it looks calmer.
REACH = 31.0

source = (DESIGN / "Logo.kt").read_text(encoding="utf-8")
LINE = re.search(r'LINE = "([^"]+)"', source).group(1)
WEIGHT, OVER, GAP = (float(re.search(rf"{name} = ([\d.]+)f", source).group(1)) for name in ("WEIGHT", "OVER", "GAP"))
AIR = 5.0


def sample(path, steps=120):
    numbers = [tuple(map(float, pair.split(","))) for pair in re.findall(r"[-\d.]+,[-\d.]+", path)]
    points = [numbers[0]]
    for i in range(1, len(numbers), 3):
        p0, (p1, p2, p3) = points[-1], numbers[i:i + 3]
        for s in range(1, steps + 1):
            t = s / steps
            u = 1 - t
            points.append(tuple(u**3 * a + 3 * u * u * t * b + 3 * u * t * t * c + t**3 * d for a, b, c, d in zip(p0, p1, p2, p3)))
    return LineString(points)


def oklch(l, c, h):
    a, b = c * math.cos(math.radians(h)), c * math.sin(math.radians(h))
    x, y, z = ((l + m * a + n * b) ** 3 for m, n in ((0.3963377774, 0.2158037573), (-0.1055613458, -0.0638541728), (-0.0894841775, -1.2914855480)))
    return (4.0767416621 * x - 3.3077115913 * y + 0.2309699292 * z,
            -1.2684380046 * x + 2.6097574011 * y - 0.3413193965 * z,
            -0.0041960863 * x - 0.7034186147 * y + 1.7076147010 * z)


def colour(l, c, h):
    """The same rule as Oklch.kt: too strong for the screen loses strength, never hue."""
    while any(v < -0.0005 or v > 1.0005 for v in oklch(l, c, h)):
        c = max(0.0, c - 0.004)
    rgb = (min(1.0, max(0.0, v)) for v in oklch(l, c, h))
    return "#" + "".join(f"{round(255 * (12.92 * v if v <= 0.0031308 else 1.055 * v ** (1 / 2.4) - 0.055)):02X}" for v in rgb)


mint = re.search(r"Mint\((.*?)\n    \)", (DESIGN / "Ribbons.kt").read_text(encoding="utf-8"), re.S).group(1)
mint = [colour(*map(float, re.findall(r"([\d.]+)f", part))) for part in re.findall(r"Oklch\(([^)]+)\)", mint)]
dark, light = mint[:2], mint[2:]

line = sample(LINE)
length = line.length
below = substring(line, 0, length * OVER).buffer(WEIGHT / 2, quad_segs=24)
cut = substring(line, length * GAP, length).buffer(WEIGHT / 2 + AIR / 2, quad_segs=24)
above = substring(line, length * (OVER - 0.02), length).buffer(WEIGHT / 2, quad_segs=24)
shape = below.difference(cut).union(above)
middle = minimum_bounding_circle(shape).centroid
size = REACH / minimum_bounding_radius(shape)
dx, dy = GRID / 2 - middle.x * size, GRID / 2 - middle.y * size
placed = translate(scale(shape, size, size, origin=(0, 0)), dx, dy).simplify(0.02)


def outline(geometry):
    parts = []
    for polygon in getattr(geometry, "geoms", [geometry]):
        for ring in (polygon.exterior, *polygon.interiors):
            parts.append("M" + "L".join(f"{x:.2f},{y:.2f}" for x, y in list(ring.coords)[:-1]) + "Z")
    return "".join(parts)


def gradient(attribute, start, end, indent, fitted=True):
    x1, y1, x2, y2 = (24, 84, 84, 26)
    if fitted:
        x1, y1, x2, y2 = x1 * size + dx, y1 * size + dy, x2 * size + dx, y2 * size + dy
    return (f'{indent}<aapt:attr name="android:{attribute}">\n'
            f'{indent}    <gradient android:type="linear" android:startX="{x1:.2f}" android:startY="{y1:.2f}" android:endX="{x2:.2f}" '
            f'android:endY="{y2:.2f}" android:startColor="{start}" android:endColor="{end}" />\n{indent}</aapt:attr>\n')


NOTE = "<!-- Made by scripts/logo.py from the line in Logo.kt. Do not edit by hand. -->\n"
SPACES = 'xmlns:android="http://schemas.android.com/apk/res/android"'
BOX = f'android:width="{GRID}dp" android:height="{GRID}dp" android:viewportWidth="{GRID}" android:viewportHeight="{GRID}"'


def write(name, text):
    (RES / name).parent.mkdir(parents=True, exist_ok=True)
    (RES / name).write_text(text, encoding="utf-8", newline="\n")


write("drawable/ic_launcher_foreground.xml",
      f'{NOTE}<vector {SPACES} xmlns:aapt="http://schemas.android.com/aapt" {BOX}>\n'
      f'    <path android:fillType="evenOdd" android:pathData="{outline(placed)}">\n{gradient("fillColor", *dark, " " * 8)}    </path>\n</vector>\n')
write("drawable/ic_launcher_monochrome.xml",
      f'{NOTE}<vector {SPACES} {BOX}>\n    <path android:fillColor="#FF000000" android:fillType="evenOdd" android:pathData="{outline(placed)}" />\n</vector>\n')

# The opening draws the line at a steady speed, and the tail runs out gently. Starting the tail at
# the speed the line already has gives the times, so nobody sees where one part hands over. The tail
# starts a little before the line ends. It has to start empty: Android shows the first value at once.
STEADY = 340
top = OVER - 0.02
HAND_OVER = round(STEADY * top / OVER)
TAIL = round(2 * (1 - top) / (OVER / STEADY))
reached = (GAP - top) / (1 - top)
LATER = round(TAIL * (1 - math.sqrt(1 - reached)))


def stroke(name, width, start, end, paint=""):
    head = (f'                <path android:name="{name}" android:pathData="{LINE}" android:strokeWidth="{width:g}" android:strokeLineCap="round" '
            f'android:strokeLineJoin="round" android:trimPathStart="{start:g}" android:trimPathEnd="{end:g}"')
    return f"{head}{paint} />\n" if paint else f'{head}>\n{gradient("strokeColor", "@color/mark_start", "@color/mark_end", " " * 20, False)}                </path>\n'


def animate(name, start, end, after, ms, how):
    return (f'    <target android:name="{name}">\n        <aapt:attr name="android:animation">\n'
            f'            <objectAnimator android:propertyName="trimPathEnd" android:valueFrom="{start:g}" android:valueTo="{end:g}" android:valueType="floatType" '
            f'android:startOffset="{after}" android:duration="{ms}" android:interpolator="@android:anim/{how}_interpolator" />\n'
            f"        </aapt:attr>\n    </target>\n")


write("drawable/opening.xml",
      f'{NOTE}<animated-vector {SPACES} xmlns:aapt="http://schemas.android.com/aapt">\n    <aapt:attr name="android:drawable">\n        <vector {BOX}>\n'
      f'            <group android:scaleX="{size:.4f}" android:scaleY="{size:.4f}" android:translateX="{dx:.3f}" android:translateY="{dy:.3f}">\n'
      + stroke("line", WEIGHT, 0, 0)
      + stroke("gap", WEIGHT + AIR, GAP, GAP, ' android:strokeColor="@color/start_background"')
      + stroke("tail", WEIGHT, top, top)
      + "            </group>\n        </vector>\n    </aapt:attr>\n"
      + animate("line", 0, OVER, 0, STEADY, "linear")
      + animate("gap", GAP, 1, HAND_OVER + LATER, TAIL - LATER, "decelerate")
      + animate("tail", top, 1, HAND_OVER, TAIL, "decelerate")
      + "</animated-vector>\n")
for folder, (start, end) in {"values": light, "values-night": dark}.items():
    write(f"{folder}/mark.xml", f'<?xml version="1.0" encoding="utf-8"?>\n{NOTE}<resources>\n    <color name="mark_start">{start}</color>\n'
                                f'    <color name="mark_end">{end}</color>\n</resources>\n')
write("values/opening.xml", f'<?xml version="1.0" encoding="utf-8"?>\n{NOTE}<resources>\n    <integer name="opening_ms">{HAND_OVER + TAIL}</integer>\n'
                          f'    <!-- Where the line sits in the opening, for the hand-over to the track. -->\n    <item name="opening_scale" type="dimen" format="float">{size:.4f}</item>\n'
                          f'    <item name="opening_x" type="dimen" format="float">{dx:.3f}</item>\n    <item name="opening_y" type="dimen" format="float">{dy:.3f}</item>\n</resources>\n')
print(f"scale {size:.3f}, opening {HAND_OVER + TAIL} ms, {len(outline(placed))} characters, dark {dark}, light {light}")

if len(sys.argv) > 1:
    from PIL import Image, ImageDraw
    zoom = 8
    sheet = Image.new("RGB", (4 * GRID * zoom // 2, GRID * zoom // 2), "#888888")
    for i, (ground, ink, mask) in enumerate((("#0A0F16", dark[0], "circle"), ("#0A0F16", dark[1], "square"), ("#D7E3F4", "#20324A", "circle"), ("#F3F6FA", light[0], "full"))):
        tile = Image.new("RGB", (GRID * zoom, GRID * zoom), "#888888")
        draw = ImageDraw.Draw(tile)
        edge = (18 * zoom, 18 * zoom, 90 * zoom, 90 * zoom)
        {"circle": draw.ellipse, "square": lambda box, fill: draw.rounded_rectangle(box, 20 * zoom, fill), "full": draw.rectangle}[mask](edge, fill=ground)
        for polygon in getattr(placed, "geoms", [placed]):
            draw.polygon([(x * zoom, y * zoom) for x, y in polygon.exterior.coords], fill=ink)
            for hole in polygon.interiors:
                draw.polygon([(x * zoom, y * zoom) for x, y in hole.coords], fill=ground)
        sheet.paste(tile.resize((GRID * zoom // 2,) * 2, Image.LANCZOS), (i * GRID * zoom // 2, 0))
    sheet.save(pathlib.Path(sys.argv[1]) / "logo.png")
