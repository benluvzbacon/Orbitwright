"""Banner and pictures for the project page, made from stills of the trailer scenes: page_pictures.py <folder with b_*.png> <docs>"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageFont

src, docs = Path(sys.argv[1]), Path(sys.argv[2]); docs.mkdir(exist_ok=True)


def still(name): return Image.open(src / f'b_{name}.png').convert('RGB')


def font(size):
    f = ImageFont.truetype('C:/Windows/Fonts/bahnschrift.ttf', size); f.set_variation_by_name('Bold'); return f


im = still('banner').crop((0, 0, 1920, 900)); im = Image.composite(im, Image.new('RGB', im.size, (14, 10, 18)), Image.linear_gradient('L').resize(im.size).point(lambda v: 255 - max(0, v - 128) * 3 // 2)); f = font(140); text, gap = 'STARK SOLUTIONS', 22
widths = [f.getlength(c) for c in text]; total = sum(widths) + gap * (len(text) - 1)
mask = Image.new('L', im.size); d = ImageDraw.Draw(mask); x = (im.width - total) / 2
for c, w in zip(text, widths): d.text((x, 690), c, font=f, fill=255); x += w + gap
glow = mask.filter(ImageFilter.GaussianBlur(16)); im.paste(Image.new('RGB', im.size, (255, 150, 60)), (0, 0), glow.point(lambda v: v * 6 // 10))
im.paste(Image.new('RGB', im.size, (255, 255, 255)), (0, 0), mask); im.save(docs / 'banner.jpg', quality=90, optimize=True)
for name in sys.argv[3:]: still(name).resize((1280, 720), Image.LANCZOS).save(docs / f'{name}.jpg', quality=87, optimize=True)
