#!/usr/bin/env python3
"""VCP돌파 투자노트 런처 아이콘·스토어 에셋 생성 (PIL + numpy).

확정 아이콘 A안: downloads/vcp-note-store-v1.0.0/icon-source-vcp-trader-a.png (1024x1024)
- 원본은 둥근 사각형 모서리 바깥이 흰색이라, 모서리 흰 픽셀을 가장 가까운 아이콘 색으로 채워
  꽉 찬 정사각형(full-bleed)으로 만든 뒤 레거시·라운드·적응형 아이콘을 만든다.
"""
import os
import numpy as np
from PIL import Image, ImageDraw

ROOT = "/workspace/tmp/vcp-note"
RES = os.path.join(ROOT, "app/src/main/res")
OUT_STORE = "/workspace/downloads/vcp-note-store-v1.0.0"
SRC = "/workspace/downloads/vcp-note-store-v1.0.0/icon-source-vcp-trader-a.png"
PREVIEW_DIR = "/workspace/work/vcp-note-icon-preview"
MASTER_DIR = "/workspace/downloads/vcp-note-store-v1.0.0"

ADAPTIVE_ART_DP = 80.0
ADAPTIVE_CANVAS_DP = 108.0

# 적응형 배경 벡터 그라디언트 — 아이콘 모서리 색과 맞춘 짙은 청록.
BG_START_RGB = (12, 66, 66)
BG_END_RGB = (22, 118, 104)


def full_bleed(src_path: str) -> Image.Image:
    """모서리의 흰 픽셀(이미지 가장자리와 연결된 흰 영역)을 가까운 아이콘 색으로 채운 꽉 찬 정사각형 아이콘."""
    from collections import deque
    im = Image.open(src_path).convert("RGB")
    a = np.asarray(im).copy()
    h, w, _ = a.shape
    mn = a.min(axis=2)
    mx = a.max(axis=2)
    near_white = (mn >= 222) & ((mx.astype(np.int32) - mn.astype(np.int32)) < 32)
    # 네 모서리에서 시작해 연결된 흰 영역만 채운다(아이콘 안쪽의 밝은 부분은 건드리지 않는다).
    filled = np.zeros((h, w), dtype=bool)
    dq = deque()
    for (sy, sx) in ((0, 0), (0, w - 1), (h - 1, 0), (h - 1, w - 1)):
        if near_white[sy, sx] and not filled[sy, sx]:
            filled[sy, sx] = True
            dq.append((sy, sx))
    while dq:
        y, x = dq.popleft()
        for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            ny, nx = y + dy, x + dx
            if 0 <= ny < h and 0 <= nx < w and not filled[ny, nx] and near_white[ny, nx]:
                filled[ny, nx] = True
                dq.append((ny, nx))
    # 가장자리의 옅은 안티앨리어싱 띠(3px)도 다시 채워, 안쪽의 진한 색만 색 원본으로 쓴다.
    src_ok = ~filled
    for _ in range(3):
        eroded = src_ok.copy()
        eroded[1:, :] &= src_ok[:-1, :]
        eroded[:-1, :] &= src_ok[1:, :]
        eroded[:, 1:] &= src_ok[:, :-1]
        eroded[:, :-1] &= src_ok[:, 1:]
        src_ok = eroded
    filled = ~src_ok
    # 가장자리부터 안쪽으로 반복 확장: 이웃한 채워진 픽셀의 평균 색을 복사한다.
    for _ in range(400):
        if not filled.any():
            break
        rgb = a.astype(np.float32)
        acc = np.zeros_like(rgb)
        cnt = np.zeros((h, w), dtype=np.float32)
        for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            sr = np.roll(rgb, dy, axis=0)
            ok = ~np.roll(filled, dy, axis=0)
            if dy == 1:
                ok[0, :] = False
            elif dy == -1:
                ok[-1, :] = False
            elif dy == 0:
                ok[:, :] = ok[:, :]
            acc += sr * ok[..., None]
            cnt += ok.astype(np.float32)
            sc = np.roll(rgb, dx, axis=1)
            ok2 = ~np.roll(filled, dx, axis=1)
            if dx == 1:
                ok2[:, 0] = False
            elif dx == -1:
                ok2[:, -1] = False
            acc += sc * ok2[..., None]
            cnt += ok2.astype(np.float32)
        todo = filled & (cnt > 0)
        if not todo.any():
            break
        a[todo] = np.clip(acc[todo] / cnt[todo][:, None], 0, 255).astype(np.uint8)
        filled[todo] = False
    return Image.fromarray(a, "RGB")


def make_full_icon(src: Image.Image, size: int, rounded=None) -> Image.Image:
    img = src.resize((size, size), Image.LANCZOS).convert("RGBA")
    mask = Image.new("L", (size * 4, size * 4), 0)
    md = ImageDraw.Draw(mask)
    s4 = size * 4
    if rounded == "circle":
        md.ellipse([0, 0, s4 - 1, s4 - 1], fill=255)
    elif rounded == "rounded":
        md.rounded_rectangle([0, 0, s4 - 1, s4 - 1], radius=int(s4 * 0.22), fill=255)
    else:
        md.rectangle([0, 0, s4, s4], fill=255)
    mask = mask.resize((size, size), Image.LANCZOS)
    img.putalpha(mask)
    return img


def make_foreground(src: Image.Image, canvas_px: int) -> Image.Image:
    art_px = int(round(canvas_px * ADAPTIVE_ART_DP / ADAPTIVE_CANVAS_DP))
    art = src.resize((art_px, art_px), Image.LANCZOS).convert("RGBA")
    mask = Image.new("L", (art_px, art_px), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, art_px - 1, art_px - 1], radius=int(art_px * 0.22), fill=255)
    art.putalpha(mask)
    out = Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
    off = (canvas_px - art_px) // 2
    out.alpha_composite(art, (off, off))
    return out


def make_monochrome(src: Image.Image, canvas_px: int) -> Image.Image:
    """밝은 글리프(흰 수축 파동 선·인물의 밝은 부분)를 흰 글리프로 추출."""
    a = np.asarray(src.resize((512, 512), Image.LANCZOS)).astype(np.float32)
    lum = 0.299 * a[..., 0] + 0.587 * a[..., 1] + 0.114 * a[..., 2]
    alpha = np.clip((lum - 218.0) / 26.0, 0.0, 1.0)
    glyph = np.zeros((512, 512, 4), dtype=np.uint8)
    glyph[..., 0:3] = 255
    glyph[..., 3] = (alpha * 255.0 + 0.5).astype(np.uint8)
    gimg = Image.fromarray(glyph, "RGBA")
    art_px = int(round(canvas_px * ADAPTIVE_ART_DP / ADAPTIVE_CANVAS_DP))
    gimg = gimg.resize((art_px, art_px), Image.LANCZOS)
    out = Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
    off = (canvas_px - art_px) // 2
    out.alpha_composite(gimg, (off, off))
    return out


def mask_shape(size, kind):
    m = Image.new("L", (size * 4, size * 4), 0)
    d = ImageDraw.Draw(m)
    s = size * 4
    if kind == "circle":
        d.ellipse([0, 0, s - 1, s - 1], fill=255)
    elif kind == "rounded":
        d.rounded_rectangle([0, 0, s - 1, s - 1], radius=int(s * 0.24), fill=255)
    return m.resize((size, size), Image.LANCZOS)


def bg_gradient(size):
    c0 = np.array(BG_START_RGB, dtype=np.float32)
    c1 = np.array(BG_END_RGB, dtype=np.float32)
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    t = (xx + yy) / (2.0 * (size - 1))
    arr = c0 + (c1 - c0) * t[..., None]
    return Image.fromarray(arr.clip(0, 255).astype(np.uint8), "RGB").convert("RGBA")


def make_preview(fg, mono, name, mask_kind, mono_mode=False):
    canvas = fg.size[0] * 4
    fg_big = fg.resize((canvas, canvas), Image.LANCZOS)
    bg_big = bg_gradient(canvas)
    comp = Image.alpha_composite(bg_big, fg_big)
    if mono_mode:
        m = mono.resize((canvas, canvas), Image.LANCZOS).split()[3]
        comp = Image.new("RGBA", (canvas, canvas), (20, 66, 66, 255))
        tint = Image.new("RGBA", (canvas, canvas), (214, 255, 245, 255))
        tint.putalpha(m)
        comp = Image.alpha_composite(comp, tint)
    margin = canvas // 6
    comp = comp.crop((margin, margin, canvas - margin, canvas - margin))
    mask = mask_shape(comp.size[0], mask_kind)
    out = Image.new("RGBA", comp.size, (242, 244, 246, 255))
    out.paste(comp, (0, 0), mask)
    out.save(os.path.join(PREVIEW_DIR, name))


def hex_color(rgb):
    return "#%02X%02X%02X" % rgb


def main():
    src = full_bleed(SRC)
    os.makedirs(MASTER_DIR, exist_ok=True)
    src.save(os.path.join(MASTER_DIR, "icon-master-fullbleed-1024.png"), optimize=True)
    densities = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
    for name, scale in densities.items():
        folder = os.path.join(RES, f"mipmap-{name}")
        os.makedirs(folder, exist_ok=True)
        legacy_size = int(round(48 * scale))
        fg_size = int(round(ADAPTIVE_CANVAS_DP * scale))
        make_full_icon(src, legacy_size, rounded="rounded").save(os.path.join(folder, "ic_launcher.png"))
        make_full_icon(src, legacy_size, rounded="circle").save(os.path.join(folder, "ic_launcher_round.png"))
        make_foreground(src, fg_size).save(os.path.join(folder, "ic_launcher_foreground.png"))
        make_monochrome(src, fg_size).save(os.path.join(folder, "ic_launcher_monochrome.png"))

    os.makedirs(OUT_STORE, exist_ok=True)
    icon512 = make_full_icon(src, 512, rounded=None).convert("RGB")
    icon512.save(os.path.join(OUT_STORE, "icon-512.png"), optimize=True)
    docs_icon = os.path.join(ROOT, "docs/icon-512.png")
    if os.path.isdir(os.path.dirname(docs_icon)):
        icon512.save(docs_icon, optimize=True)

    os.makedirs(PREVIEW_DIR, exist_ok=True)
    fg432 = make_foreground(src, 432)
    mono432 = make_monochrome(src, 432)
    fg432.save(os.path.join(PREVIEW_DIR, "adaptive_foreground_432.png"))
    mono432.save(os.path.join(PREVIEW_DIR, "adaptive_monochrome_432.png"))
    for kind in ("circle", "rounded"):
        make_preview(fg432, mono432, f"preview_{kind}.png", kind)
    make_preview(fg432, mono432, "preview_monochrome.png", "circle", mono_mode=True)
    print("icons done: adaptive art dp =", ADAPTIVE_ART_DP,
          "bg =", hex_color(BG_START_RGB), "->", hex_color(BG_END_RGB))


if __name__ == "__main__":
    main()
