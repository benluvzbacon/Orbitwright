"""The picture for the video and the project page, from a still of the scene film_omen: cover.py <still.png> <out.jpg> [line above the name]
Light falls off towards the corners, the name stands below in one or two lines."""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance, ImageFilter, ImageFont

W, H = 1920, 1080
im = Image.open(sys.argv[1]).convert('RGB').resize((W, H), Image.LANCZOS); im = ImageEnhance.Contrast(ImageEnhance.Color(im).enhance(1.28)).enhance(1.12)
x = np.asarray(im, np.float32); yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
x *= (1 - .42 * np.clip(np.hypot((xx - W / 2) / W, (yy - H * .42) / H) * 1.55 - .45, 0, 1))[..., None]                 # corners
x *= (1 - .72 * np.clip((yy - H * .60) / (H * .34), 0, 1) ** 1.3)[..., None]                                            # ground for the letters
im = Image.fromarray(np.clip(x, 0, 255).astype(np.uint8)).convert('RGBA')


def font(size, style='Bold'):
    f = ImageFont.truetype('C:/Windows/Fonts/bahnschrift.ttf', size); f.set_variation_by_name(style); return f


def lettering(text, f, y, gap, colour, edge, left=None):
    w = sum(f.getlength(c) for c in text) + gap * (len(text) - 1); at = (W - w) / 2 if left is None else left; mask = Image.new('L', (W, H)); d = ImageDraw.Draw(mask)
    for c in text: d.text((at, y), c, font=f, fill=255); at += f.getlength(c) + gap
    fat = mask.filter(ImageFilter.MaxFilter(2 * edge + 1)) if edge else mask
    im.paste((4, 9, 16, 255), (0, 0), fat.filter(ImageFilter.GaussianBlur(14)).point(lambda v: min(255, int(v * 1.1)))); im.paste((6, 14, 24, 255), (0, 0), fat); im.paste(colour, (0, 0), mask); return w


name = lettering('STARK SOLUTIONS', font(196), 832, 8, (255, 255, 255, 255), 7)
if len(sys.argv) > 3:
    text = sys.argv[3]; f = font(62); w = sum(f.getlength(c) for c in text) + 5 * (len(text) - 1); d = ImageDraw.Draw(im); x0 = (W - name) / 2 + 8; d.rounded_rectangle((x0, 752, x0 + w + 56, 836), 14, fill=(255, 176, 46, 255)); at = x0 + 28
    for c in text: d.text((at, 760), c, font=f, fill=(20, 14, 4, 255)); at += f.getlength(c) + 5
im.convert('RGB').resize((1280, 720), Image.LANCZOS).save(sys.argv[2], quality=93, optimize=True)
