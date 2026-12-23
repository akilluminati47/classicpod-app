"""Draws the uPod icon: a clip-on player with a wheel and no screen, shaded the way PodBody.java shades the app's players.

    python tools/icon/make_icon.py

Writes the launcher icons into app/src/main/res and the plain pictures (player.svg, icon.svg, player.png, icon-512.png)
next to this file. Needs Pillow, and Chrome or Edge to turn the SVG into pixels.
"""

import subprocess
import tempfile
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
RES = HERE.parents[1] / "app" / "src" / "main" / "res"
BROWSERS = [
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
]
RATIO = 29.0 / 31.6                             # Apple's own measurements: a little wider than tall
TOP, BOTTOM = "#66a2d9", "#2d66a9"
WHEEL, LABEL, PLAY = "#f9fbfe", "#a2aab0", "#b3babe"
SKY = ("#eaf6ff", "#a5d6fa")


def player(x, y, w):
    """The blue clip-on player as SVG, its top left corner at x, y. The same numbers as clip(), hollow() and pad() in PodBody.java."""
    h, r = w * RATIO, w * .012
    cx, cy, ring, button = x + w / 2, y + h / 2, w * .396, w * .236
    stop = lambda at, color, alpha=1: f'<stop offset="{at}" stop-color="{color}"' + (f' stop-opacity="{alpha:.3f}"' if alpha < 1 else "") + "/>"
    knob = "".join(stop(o, c) for o, c in ((0, "#4a4d52"), (.08, "#80848a"), (.16, "#c6cad0"), (.3, "#b2b7bd"), (.38, "#6a6e74"),
                                          (.62, "#55595f"), (.72, "#b4b9bf"), (.86, "#caced4"), (.93, "#6a6e74"), (1, "#44474c")))
    knobs = "".join(f'<rect x="{x + at * w:.3f}" y="{y - .0115 * w:.3f}" width="{.086 * w:.3f}" height="{.03 * w:.3f}" rx="{.005 * w:.3f}" fill="url(#knob)"/>' for at in (.553, .782))
    glow = "".join(stop(o, "#fff", a / 255) for o, a in ((.007, 0), (.01, 20), (.014, 60), (.019, 66), (.034, 48), (.05, 24), (.065, 6), (.08, 0),
                                                        (.964, 0), (.972, 28), (.98, 58), (.988, 76), (.992, 56), (.996, 0)))
    dusk = "".join(stop(o, "#000", a / 255) for o, a in ((0, 140), (.006, 70), (.01, 0), (.5, 0), (.915, 10), (.946, 40), (.956, 30), (.964, 0), (.994, 0), (1, 115)))
    steps = (0, .03, .12, .29, .56, 1)
    fade = lambda most, back: "".join(stop(i / 5, "#102030", most / 255 * (steps[5 - i] if back else steps[i])) for i in range(6))
    axis = f'gradientUnits="userSpaceOnUse" x1="{cx - .4 * ring:.3f}" y1="{cy - .92 * ring:.3f}" x2="{cx + .4 * ring:.3f}" y2="{cy + .92 * ring:.3f}"'
    disc = f'gradientUnits="userSpaceOnUse" cx="{cx:.3f}" cy="{cy:.3f}" r="{ring:.3f}"'
    edge = button / ring
    mark = lambda a, t, wide, tall: f"M{a:.3f} {t - tall:.3f}L{a + wide:.3f} {t:.3f}L{a:.3f} {t + tall:.3f}Z"
    bar = lambda a, b, c, d: f"M{a:.3f} {b:.3f}H{c:.3f}V{d:.3f}H{a:.3f}Z"
    reach, half, thick = ring * .8, ring * .0765, ring * .016
    signs = bar(cx - half, cy - reach - thick, cx + half, cy - reach + thick) + bar(cx - thick, cy - reach - half, cx + thick, cy - reach + half)
    signs += bar(cx - half, cy + reach - thick, cx + half, cy + reach + thick)
    for way in (-1, 1):
        a = cx + way * ring * .695
        signs += mark(a, cy, way * ring * .091, ring * .0565) + mark(a + way * ring * .096, cy, way * ring * .091, ring * .0565)
        signs += bar(a + way * ring * .192, cy - ring * .0565, a + way * ring * .214, cy + ring * .0565)
    play = mark(cx - ring * .162, cy, ring * .157, ring * .084)
    for a, b in ((.061, .096), (.147, .182)):
        play += bar(cx + ring * a, cy - ring * .0755, cx + ring * b, cy + ring * .0755)
    case = f'x="{x:.3f}" y="{y:.3f}" width="{w:.3f}" height="{h:.3f}" rx="{r:.3f}"'
    round_ = f'<circle cx="{cx:.3f}" cy="{cy:.3f}"'
    return f"""
  <defs>
    <linearGradient id="knob">{knob}</linearGradient>
    <linearGradient id="metal" gradientUnits="userSpaceOnUse" x1="0" y1="{y:.3f}" x2="0" y2="{y + h:.3f}">{stop(0, TOP)}{stop(1, BOTTOM)}</linearGradient>
    <linearGradient id="glow">{glow}</linearGradient>
    <linearGradient id="dusk">{dusk}</linearGradient>
    <linearGradient id="far" {axis}>{fade(61, False)}</linearGradient>
    <linearGradient id="near" {axis}>{fade(51, True)}</linearGradient>
    <radialGradient id="rim" {disc}>{stop(f"{edge:.3f}", "#000")}{stop(1, "#fff")}</radialGradient>
    <radialGradient id="hub" {disc}>{stop(f"{edge:.3f}", "#fff")}{stop(1, "#000")}</radialGradient>
    <mask id="outer">{round_} r="{ring:.3f}" fill="url(#rim)"/></mask>
    <mask id="inner">{round_} r="{ring:.3f}" fill="url(#hub)"/></mask>
  </defs>
  {knobs}
  <rect {case} fill="url(#metal)"/>
  <rect {case} fill="url(#glow)" style="mix-blend-mode:plus-lighter"/>
  <rect {case} fill="url(#dusk)"/>
  <rect x="{x + r:.3f}" y="{y + h - .004 * w:.3f}" width="{w - 2 * r:.3f}" height="{.004 * w:.3f}" fill-opacity=".37"/>
  {round_} r="{ring:.3f}" fill="{WHEEL}"/>
  {round_} r="{ring:.3f}" fill="url(#far)" mask="url(#outer)"/>
  {round_} r="{ring:.3f}" fill="url(#near)" mask="url(#inner)"/>
  {round_} r="{button:.3f}" fill="url(#metal)"/>
  {round_} r="{ring:.3f}" fill="none" stroke="#000" stroke-opacity=".27" stroke-width="{ring * .007:.3f}"/>
  {round_} r="{button:.3f}" fill="none" stroke="#000" stroke-opacity=".27" stroke-width="{ring * .007:.3f}"/>
  <path d="{signs}" fill="{LABEL}"/>
  <path d="{play}" fill="{PLAY}"/>"""


def svg(size, inner):
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {size} {size}">{inner}\n</svg>\n'


def shadow(x, y, w):
    h = w * RATIO
    return (f'\n  <filter id="soft" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="{w * .045:.3f}"/></filter>'
            f'<rect x="{x + w * .03:.3f}" y="{y + w * .075:.3f}" width="{w * .94:.3f}" height="{h:.3f}" rx="{w * .02:.3f}" fill="#0b4a82" fill-opacity=".38" filter="url(#soft)"/>')


def sky(size, radius=0):
    return (f'<linearGradient id="sky" x2="0" y2="1"><stop stop-color="{SKY[0]}"/><stop offset="1" stop-color="{SKY[1]}"/></linearGradient>'
            f'<rect width="{size}" height="{size}" rx="{radius}" fill="url(#sky)"/>')


def render(text, size):
    browser = next(b for b in BROWSERS if Path(b).exists())
    with tempfile.TemporaryDirectory() as tmp:
        page, shot = Path(tmp) / "icon.html", Path(tmp) / "icon.png"
        page.write_text(f'<style>html,body{{margin:0;background:transparent;overflow:hidden}}svg{{display:block;width:{size}px;height:{size}px}}</style>{text}', encoding="utf-8")
        subprocess.run([browser, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
                        "--default-background-color=00000000", f"--user-data-dir={tmp}\\profile", f"--window-size={size},{size}",
                        f"--screenshot={shot}", page.as_uri()], check=True, capture_output=True)
        with Image.open(shot) as image:
            image = image.convert("RGBA")
            assert image.size == (size, size), image.size
            return image


def main():
    # the player on its own, filling the picture
    alone = svg(512, player(512 / 2 - 440 / 2, 512 / 2 - 440 * RATIO / 2, 440))
    (HERE / "player.svg").write_text(alone, encoding="utf-8", newline="\n")
    render(alone, 1024).save(HERE / "player.png", optimize=True)

    # the whole icon as one picture: web page, and Android before version 8
    w = 380
    whole = svg(512, sky(512, 116) + shadow(256 - w / 2, 256 - w * RATIO / 2, w) + player(256 - w / 2, 256 - w * RATIO / 2, w))
    (HERE / "icon.svg").write_text(whole, encoding="utf-8", newline="\n")
    big = render(whole, 1024)
    big.resize((512, 512), Image.LANCZOS).save(HERE / "icon-512.png", optimize=True)

    # Android 8 and newer cuts the shape itself: 108 units, of which a circle of 66 is always seen
    w = 47
    front = render(svg(108, shadow(54 - w / 2, 54 - w * RATIO / 2, w) + player(54 - w / 2, 54 - w * RATIO / 2, w)), 1296)
    for name, scale in (("mdpi", 1), ("hdpi", 1.5), ("xhdpi", 2), ("xxhdpi", 3), ("xxxhdpi", 4)):
        folder = RES / f"mipmap-{name}"
        folder.mkdir(exist_ok=True)
        big.resize((round(48 * scale),) * 2, Image.LANCZOS).save(folder / "ic_launcher.webp", lossless=True, method=6)
        front.resize((round(108 * scale),) * 2, Image.LANCZOS).save(folder / "ic_launcher_front.webp", lossless=True, method=6)

    # how launchers will cut it
    sheet = Image.new("RGBA", (1000, 260), (28, 32, 40, 255))
    back = render(svg(108, sky(108)), 648)
    icon = Image.alpha_composite(back, front.resize((648, 648), Image.LANCZOS)).crop((108, 108, 540, 540))
    for i, kind in enumerate(("circle", "squircle", "square")):
        mask = Image.new("L", (432, 432), 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, 431, 431), {"circle": 216, "squircle": 130, "square": 48}[kind], fill=255)
        cut = Image.new("RGBA", icon.size)
        cut.paste(icon, mask=mask)
        sheet.alpha_composite(cut.resize((200, 200), Image.LANCZOS), (20 + i * 220, 30))
    for i, size in enumerate((96, 48, 32)):
        sheet.alpha_composite(big.resize((size, size), Image.LANCZOS), (700 + (0, 116, 184)[i], 82 + (96 - size) // 2))
    sheet.save(Path(tempfile.gettempdir()) / "upod-icon-sheet.png")
    print("sheet:", Path(tempfile.gettempdir()) / "upod-icon-sheet.png")


if __name__ == "__main__":
    main()
