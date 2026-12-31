#!/usr/bin/env python3
"""VCP돌파 투자노트 Play Store 기능 그래픽 (1024x500) 생성 — PIL. (실존 인물·상표 금지어 0건)"""
import os
from PIL import Image, ImageDraw, ImageFont, ImageFilter

OUT = "/workspace/downloads/vcp-note-store-v1.0.0/feature-graphic-1024x500.png"
ICON = "/workspace/downloads/vcp-note-store-v1.0.0/icon-512.png"
SHOT = "/workspace/downloads/vcp-note-store-v1.0.0/screenshots/01_stocks.png"
FONT = "/workspace/tools/fonts/NotoSansCJKkr-Regular.ttf"
W, H = 1024, 500
TEAL = (14, 143, 132)
TEAL_DEEP = (10, 110, 102)
TEAL_SOFT = (227, 245, 241)
TEXT = (25, 31, 40)
SUB = (78, 89, 104)
LINE = (229, 232, 235)
GROUND = (242, 244, 246)
AMBER_BG = (255, 244, 229)
AMBER_BORDER = (245, 158, 11)
AMBER_TEXT = (180, 83, 9)


def font(sz):
    return ImageFont.truetype(FONT, sz)


def text(draw, xy, s, size, fill, bold=0, anchor="la", spacing=8):
    f = font(size)
    if "\n" in s:
        y = xy[1]
        for line in s.split("\n"):
            draw.text((xy[0], y), line, font=f, fill=fill, anchor=anchor, stroke_width=bold, stroke_fill=fill)
            y += size + spacing
    else:
        draw.text(xy, s, font=f, fill=fill, anchor=anchor, stroke_width=bold, stroke_fill=fill)


def rounded(draw, box, r, fill, outline=None, width=1):
    draw.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)


img = Image.new("RGB", (W, H), (237, 247, 244))
px = img.load()
for y in range(H):
    for x in range(W):
        t = min(1.0, max(0.0, (x / W) * 0.65 + (y / H) * 0.35))
        r = int(235 + (205 - 235) * t)
        g = int(247 + (232 - 247) * t)
        b = int(244 + (228 - 244) * t)
        px[x, y] = (r, g, b)

overlay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
od = ImageDraw.Draw(overlay)
od.ellipse([640, -170, 1140, 330], fill=(14, 143, 132, 26))
od.ellipse([-150, 350, 250, 750], fill=(14, 143, 132, 16))
img = Image.alpha_composite(img.convert("RGBA"), overlay).convert("RGB")
d = ImageDraw.Draw(img)

# 앱 아이콘
icon = Image.open(ICON).resize((112, 112), Image.LANCZOS)
mask = Image.new("L", (112, 112), 0)
ImageDraw.Draw(mask).rounded_rectangle([0, 0, 111, 111], radius=27, fill=255)
img.paste(icon, (56, 42), mask)
d = ImageDraw.Draw(img)

# 상단 배지
badge = "Stage 2 상승 추세 + VCP 돌파 매매법"
bw = font(17).getlength(badge) + 30
rounded(d, [184, 54, 184 + bw, 90], 18, TEAL_SOFT, outline=(168, 219, 211), width=2)
text(d, (184 + bw / 2, 72), badge, 17, TEAL_DEEP, bold=1, anchor="mm")

text(d, (56, 158), "VCP돌파 투자노트", 58, TEXT, bold=2)
text(d, (60, 236), "8대 추세 조건 · VCP 수축 패턴 · 피봇 돌파 · 손익비 3R 계산기\n10개 나라 시장별 후보와 과거 회차 백테스트", 21, SUB, spacing=10)


# 기능 칩
def chip(x, label, bg, fg, outline=None):
    w = font(16).getlength(label) + 32
    rounded(d, [x, 342, x + w, 382], 20, bg, outline=outline, width=2)
    text(d, (x + w / 2, 362), label, 16, fg, bold=1, anchor="mm")
    return x + w + 8


cx = 58
cx = chip(cx, "10개 시장", TEAL_DEEP, (255, 255, 255))
cx = chip(cx, "VCP 스캐너", (255, 255, 255), SUB, outline=LINE)
cx = chip(cx, "8조건 배지", (255, 255, 255), SUB, outline=LINE)
cx = chip(cx, "3R 계산기", (255, 255, 255), SUB, outline=LINE)
cx = chip(cx, "회차 백테스트", (255, 255, 255), SUB, outline=LINE)

# 투자 주의 스트립
rounded(d, [58, 408, 58 + 620, 462], 16, AMBER_BG, outline=AMBER_BORDER, width=2)
d.ellipse([58 + 16, 421, 58 + 44, 449], fill=AMBER_BORDER)
text(d, (58 + 30, 434), "!", 20, (255, 255, 255), bold=2, anchor="mm")
text(d, (58 + 54, 435), "참고용으로만 활용해 주세요. 투자 판단과 책임은 본인에게 있습니다.", 17, AMBER_TEXT, bold=1, anchor="lm")

# ───────── 오른쪽 폰 목업 (실제 앱 스크린샷) ─────────
px0, py0, px1, py1 = 712, 34, 980, 500
shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
sd = ImageDraw.Draw(shadow)
sd.rounded_rectangle([px0 - 4, py0 + 10, px1 + 4, py1 + 10], radius=42, fill=(25, 31, 40, 46))
shadow = shadow.filter(ImageFilter.GaussianBlur(18))
img = Image.alpha_composite(img.convert("RGBA"), shadow).convert("RGB")
d = ImageDraw.Draw(img)
rounded(d, [px0, py0, px1, py1], 40, (255, 255, 255), outline=LINE, width=2)

inner_w = (px1 - 8) - (px0 + 8)
shot = Image.open(SHOT).convert("RGB")
scale = inner_w / shot.width
shot_h = int(shot.height * scale)
shot = shot.resize((inner_w, shot_h), Image.LANCZOS)
mask2 = Image.new("L", (inner_w, py1 - (py0 + 8)), 0)
ImageDraw.Draw(mask2).rounded_rectangle([0, 0, inner_w - 1, mask2.height + 60], radius=32, fill=255)
img.paste(shot.crop((0, 0, inner_w, mask2.height)), (px0 + 8, py0 + 8), mask2)
d = ImageDraw.Draw(img)

os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT, optimize=True)
print("saved", OUT, img.size)
