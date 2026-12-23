#!/usr/bin/env python3
"""Generate Play icon (512) and feature graphic (1024x500) for Nesthaven."""
from PIL import Image, ImageDraw, ImageFont
import math, os

ROOT = os.path.join(os.path.dirname(__file__), "..", "docs", "play")
SLATE = (46, 64, 87)
SLATE_DARK = (32, 45, 63)
CREAM = (255, 249, 242)
GOLD = (246, 193, 119)
TERRA = (201, 123, 93)
PEACH = (232, 180, 160)
SAGE = (125, 155, 118)
BOLD = "/usr/share/fonts/truetype/noto/NotoSans-Bold.ttf"
REG = "/usr/share/fonts/truetype/noto/NotoSans-Regular.ttf"

def draw_motif(d, cx, cy, scale):
    """Crescent moon + egg in a nest, centered at cx,cy."""
    # crescent: gold circle minus offset slate circle (drawn on temp layer)
    r = 95 * scale
    moon = Image.new("RGBA", (int(r*2.6), int(r*2.6)), (0,0,0,0))
    md = ImageDraw.Draw(moon)
    md.ellipse([r*0.3, r*0.3, r*0.3+2*r, r*0.3+2*r], fill=GOLD+(255,))
    md.ellipse([r*0.95, r*0.05, r*0.95+2*r*0.88, r*0.05+2*r*0.88], fill=(0,0,0,0))
    # punch-out via alpha composite trick: redraw offset with destination-out
    punch = Image.new("RGBA", moon.size, (0,0,0,0))
    pd = ImageDraw.Draw(punch)
    pd.ellipse([r*0.95, r*0.05, r*0.95+2*r*0.88, r*0.05+2*r*0.88], fill=(0,0,0,255))
    from PIL import ImageChops
    alpha = ImageChops.subtract(moon.split()[3], punch.split()[3])
    moon.putalpha(alpha)
    return moon, (int(cx - moon.width/2 + 30*scale), int(cy - 150*scale))

def nest_and_egg(img, cx, cy, scale):
    d = ImageDraw.Draw(img, "RGBA")
    # egg
    ew, eh = 92*scale, 118*scale
    d.ellipse([cx-ew/2, cy-eh, cx+ew/2, cy+eh*0.35], fill=CREAM)
    d.ellipse([cx-ew/4, cy-eh*0.82, cx+ew*0.08, cy-eh*0.45], fill=(255,255,255,120))
    # nest arcs
    for i, (w, col) in enumerate([(300, PEACH), (262, TERRA), (220, (168, 96, 70))]):
        ww = w*scale
        top = cy - 6*scale + i*30*scale
        d.pieslice([cx-ww/2, top-58*scale, cx+ww/2, top+92*scale], start=8, end=172, fill=col)
    # twig strokes
    for ang in range(-55, 60, 14):
        rad = math.radians(ang)
        x1 = cx + 118*scale*math.sin(rad)
        y1 = cy + 52*scale*math.cos(rad) + 6*scale
        x2 = cx + 148*scale*math.sin(rad)
        y2 = cy + 74*scale*math.cos(rad) + 2*scale
        d.line([x1, y1, x2, y2], fill=(120, 70, 50), width=max(2, int(5*scale)))

def icon():
    img = Image.new("RGB", (512, 512), SLATE)
    d = ImageDraw.Draw(img, "RGBA")
    # soft radial glow
    for r in range(340, 0, -12):
        alpha = int(28 * (1 - r/340))
        d.ellipse([256-r, 230-r, 256+r, 230+r], fill=(120, 150, 190, alpha))
    # stars
    for (x, y, s) in [(90,90,5),(420,70,4),(455,180,5),(70,210,4),(150,60,3),(380,130,3)]:
        d.ellipse([x-s, y-s, x+s, y+s], fill=(255,246,230,220))
    moon, pos = draw_motif(d, 256, 256, 1.0)
    img.paste(moon, pos, moon)
    nest_and_egg(img, 256, 330, 1.0)
    img.save(os.path.join(ROOT, "icon-512.png"))

def feature():
    img = Image.new("RGB", (1024, 500), SLATE_DARK)
    d = ImageDraw.Draw(img, "RGBA")
    for x in range(1024):
        t = x/1024
        col = tuple(int(SLATE_DARK[i] + (SLATE[i]-SLATE_DARK[i])*t) for i in range(3))
        d.line([(x,0),(x,500)], fill=col)
    for (x, y, s) in [(60,60,4),(180,40,3),(520,70,4),(640,45,3),(950,80,4),(880,420,3),(90,440,3)]:
        d.ellipse([x-s, y-s, x+s, y+s], fill=(255,246,230,200))
    moon, pos = draw_motif(d, 830, 210, 0.72)
    img.paste(moon, pos, moon)
    nest_and_egg(img, 800, 300, 0.82)
    d = ImageDraw.Draw(img, "RGBA")
    d.text((64, 96), "Nesthaven", font=ImageFont.truetype(BOLD, 84), fill=CREAM)
    d.text((66, 196), "Private baby logbook", font=ImageFont.truetype(BOLD, 40), fill=GOLD)
    d.text((66, 262), "Feeds · diapers · sleep — one thumb at 3am.", font=ImageFont.truetype(REG, 29), fill=(232,238,246))
    d.text((66, 306), "No account. No ads. No cloud.", font=ImageFont.truetype(REG, 29), fill=(232,238,246))
    d.text((66, 350), "Your baby's data never leaves your phone.", font=ImageFont.truetype(REG, 29), fill=(232,238,246))
    # pill
    d.rounded_rectangle([64, 404, 470, 452], radius=24, fill=TERRA)
    d.text((92, 414), "Free core logging forever", font=ImageFont.truetype(BOLD, 26), fill=(255,255,255))
    img.save(os.path.join(ROOT, "feature-graphic-1024x500.png"))

if __name__ == "__main__":
    os.makedirs(ROOT, exist_ok=True)
    icon(); feature()
    print("wrote", os.listdir(ROOT))
