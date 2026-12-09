"""Resolution-independent vector military aerospace stencil decals & technical markings.

Pure geometric stroke font (no OS font dependency) for crisp Destiny/Overwatch-style
panel numbers (CYS-01, SEC-A, ARM, SAFE, LOCK, MK-IV), directional chevrons, and datum ticks.
"""
from __future__ import annotations

import numpy as np
from PIL import Image, ImageDraw

# Minimal geometric 5x7 aerospace stencil strokes in normalized (0..1, 0..1) box
_GLYPHS: dict[str, list[tuple[float, float, float, float]]] = {
    "0": [(0.1, 0.0, 0.9, 0.0), (0.9, 0.0, 0.9, 1.0), (0.9, 1.0, 0.1, 1.0), (0.1, 1.0, 0.1, 0.0), (0.2, 0.8, 0.8, 0.2)],
    "1": [(0.5, 0.0, 0.5, 1.0), (0.2, 0.2, 0.5, 0.0), (0.2, 1.0, 0.8, 1.0)],
    "2": [(0.1, 0.0, 0.9, 0.0), (0.9, 0.0, 0.9, 0.5), (0.9, 0.5, 0.1, 0.5), (0.1, 0.5, 0.1, 1.0), (0.1, 1.0, 0.9, 1.0)],
    "3": [(0.1, 0.0, 0.9, 0.0), (0.9, 0.0, 0.9, 1.0), (0.2, 0.5, 0.9, 0.5), (0.1, 1.0, 0.9, 1.0)],
    "4": [(0.1, 0.0, 0.1, 0.55), (0.1, 0.55, 0.95, 0.55), (0.75, 0.0, 0.75, 1.0)],
    "5": [(0.9, 0.0, 0.1, 0.0), (0.1, 0.0, 0.1, 0.48), (0.1, 0.48, 0.9, 0.48), (0.9, 0.48, 0.9, 1.0), (0.9, 1.0, 0.1, 1.0)],
    "6": [(0.9, 0.0, 0.1, 0.0), (0.1, 0.0, 0.1, 1.0), (0.1, 1.0, 0.9, 1.0), (0.9, 1.0, 0.9, 0.5), (0.9, 0.5, 0.1, 0.5)],
    "7": [(0.1, 0.0, 0.9, 0.0), (0.9, 0.0, 0.35, 1.0)],
    "8": [(0.1, 0.0, 0.9, 0.0), (0.9, 0.0, 0.9, 1.0), (0.9, 1.0, 0.1, 1.0), (0.1, 1.0, 0.1, 0.0), (0.1, 0.5, 0.9, 0.5)],
    "9": [(0.1, 0.0, 0.9, 0.0), (0.9, 0.0, 0.9, 1.0), (0.1, 0.0, 0.1, 0.5), (0.1, 0.5, 0.9, 0.5), (0.1, 1.0, 0.9, 1.0)],
    "A": [(0.1, 1.0, 0.5, 0.0), (0.5, 0.0, 0.9, 1.0), (0.25, 0.65, 0.75, 0.65)],
    "B": [(0.1, 0.0, 0.1, 1.0), (0.1, 0.0, 0.8, 0.0), (0.8, 0.0, 0.8, 0.46), (0.1, 0.48, 0.9, 0.48), (0.9, 0.48, 0.9, 1.0), (0.1, 1.0, 0.9, 1.0)],
    "C": [(0.9, 0.0, 0.1, 0.0), (0.1, 0.0, 0.1, 1.0), (0.1, 1.0, 0.9, 1.0)],
    "D": [(0.1, 0.0, 0.1, 1.0), (0.1, 0.0, 0.72, 0.0), (0.72, 0.0, 0.92, 0.25), (0.92, 0.25, 0.92, 0.75), (0.92, 0.75, 0.72, 1.0), (0.72, 1.0, 0.1, 1.0)],
    "E": [(0.9, 0.0, 0.1, 0.0), (0.1, 0.0, 0.1, 1.0), (0.1, 0.5, 0.75, 0.5), (0.1, 1.0, 0.9, 1.0)],
    "F": [(0.9, 0.0, 0.1, 0.0), (0.1, 0.0, 0.1, 1.0), (0.1, 0.5, 0.75, 0.5)],
    "G": [(0.9, 0.0, 0.1, 0.0), (0.1, 0.0, 0.1, 1.0), (0.1, 1.0, 0.9, 1.0), (0.9, 1.0, 0.9, 0.52), (0.9, 0.52, 0.5, 0.52)],
    "H": [(0.1, 0.0, 0.1, 1.0), (0.9, 0.0, 0.9, 1.0), (0.1, 0.5, 0.9, 0.5)],
    "I": [(0.2, 0.0, 0.8, 0.0), (0.5, 0.0, 0.5, 1.0), (0.2, 1.0, 0.8, 1.0)],
    "K": [(0.1, 0.0, 0.1, 1.0), (0.9, 0.0, 0.15, 0.52), (0.25, 0.45, 0.9, 1.0)],
    "L": [(0.1, 0.0, 0.1, 1.0), (0.1, 1.0, 0.9, 1.0)],
    "M": [(0.1, 1.0, 0.1, 0.0), (0.1, 0.0, 0.5, 0.55), (0.5, 0.55, 0.9, 0.0), (0.9, 0.0, 0.9, 1.0)],
    "N": [(0.1, 1.0, 0.1, 0.0), (0.1, 0.0, 0.9, 1.0), (0.9, 1.0, 0.9, 0.0)],
    "O": [(0.1, 0.0, 0.9, 0.0), (0.9, 0.0, 0.9, 1.0), (0.9, 1.0, 0.1, 1.0), (0.1, 1.0, 0.1, 0.0)],
    "P": [(0.1, 1.0, 0.1, 0.0), (0.1, 0.0, 0.9, 0.0), (0.9, 0.0, 0.9, 0.52), (0.9, 0.52, 0.1, 0.52)],
    "R": [(0.1, 1.0, 0.1, 0.0), (0.1, 0.0, 0.9, 0.0), (0.9, 0.0, 0.9, 0.48), (0.9, 0.48, 0.1, 0.48), (0.45, 0.48, 0.9, 1.0)],
    "S": [(0.9, 0.0, 0.1, 0.0), (0.1, 0.0, 0.1, 0.48), (0.1, 0.48, 0.9, 0.48), (0.9, 0.48, 0.9, 1.0), (0.9, 1.0, 0.1, 1.0)],
    "T": [(0.05, 0.0, 0.95, 0.0), (0.5, 0.0, 0.5, 1.0)],
    "U": [(0.1, 0.0, 0.1, 1.0), (0.1, 1.0, 0.9, 1.0), (0.9, 1.0, 0.9, 0.0)],
    "V": [(0.1, 0.0, 0.5, 1.0), (0.5, 1.0, 0.9, 0.0)],
    "W": [(0.05, 0.0, 0.25, 1.0), (0.25, 1.0, 0.5, 0.45), (0.5, 0.45, 0.75, 1.0), (0.75, 1.0, 0.95, 0.0)],
    "X": [(0.1, 0.0, 0.9, 1.0), (0.9, 0.0, 0.1, 1.0)],
    "Y": [(0.1, 0.0, 0.5, 0.5), (0.9, 0.0, 0.5, 0.5), (0.5, 0.5, 0.5, 1.0)],
    "Z": [(0.1, 0.0, 0.9, 0.0), (0.9, 0.0, 0.1, 1.0), (0.1, 1.0, 0.9, 1.0)],
    "-": [(0.18, 0.5, 0.82, 0.5)],
    "/": [(0.8, 0.0, 0.2, 1.0)],
    ".": [(0.45, 0.9, 0.55, 1.0)],
}


def draw_stencil(img_u8: np.ndarray, text: str, x_frac: float, y_frac: float,
                 h_frac: float = 0.032, rgb: tuple[int, int, int] = (205, 215, 228),
                 alpha: int = 195) -> np.ndarray:
    """Overlay crisp aerospace vector stencil text onto an RGBA uint8 numpy array."""
    s = img_u8.shape[0]
    overlay = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(overlay)
    ch_h = max(6, int(h_frac * s))
    ch_w = max(4, int(ch_h * 0.64))
    gap = max(2, int(ch_w * 0.36))
    stroke = max(1, int(ch_h * 0.14))
    cx = int(x_frac * s)
    cy = int(y_frac * s)
    col = (*rgb, alpha)

    for ch in text.upper():
        if ch == " ":
            cx += ch_w + gap
            continue
        for x0, y0, x1, y1 in _GLYPHS.get(ch, []):
            d.line([cx + x0 * ch_w, cy + y0 * ch_h, cx + x1 * ch_w, cy + y1 * ch_h], fill=col, width=stroke)
        cx += ch_w + gap

    ov = np.asarray(overlay, dtype=np.float32)
    a = ov[:, :, 3:4] / 255.0
    out = img_u8.astype(np.float32)
    out[:, :, :3] = out[:, :, :3] * (1.0 - a) + ov[:, :, :3] * a
    return np.clip(np.rint(out), 0, 255).astype(np.uint8)


def draw_chevrons(img_u8: np.ndarray, x_frac: float, y_frac: float, count: int = 3,
                  h_frac: float = 0.028, rgb: tuple[int, int, int] = (225, 165, 52),
                  alpha: int = 210, right: bool = True) -> np.ndarray:
    """Draw directional military aerospace alignment chevrons (>>>)."""
    s = img_u8.shape[0]
    overlay = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(overlay)
    hh = max(5, int(h_frac * s))
    hw = max(4, int(hh * 0.55))
    step = int(hw * 1.45)
    stroke = max(2, int(hh * 0.18))
    x0 = int(x_frac * s)
    y0 = int(y_frac * s)
    col = (*rgb, alpha)
    for i in range(count):
        bx = x0 + i * step
        if right:
            d.line([(bx, y0), (bx + hw, y0 + hh // 2), (bx, y0 + hh)], fill=col, width=stroke)
        else:
            d.line([(bx + hw, y0), (bx, y0 + hh // 2), (bx + hw, y0 + hh)], fill=col, width=stroke)
    ov = np.asarray(overlay, dtype=np.float32)
    a = ov[:, :, 3:4] / 255.0
    out = img_u8.astype(np.float32)
    out[:, :, :3] = out[:, :, :3] * (1.0 - a) + ov[:, :, :3] * a
    return np.clip(np.rint(out), 0, 255).astype(np.uint8)


def draw_hazard_band(img_u8: np.ndarray, x0: float, y0: float, x1: float, y1: float,
                     stripes: int = 10, c1=(214, 152, 38), c2=(22, 26, 32), alpha: int = 235) -> np.ndarray:
    """Draw a clean clipped military caution stripe inlay inside a recessed region."""
    s = img_u8.shape[0]
    px0, py0 = int(x0 * s), int(y0 * s)
    px1, py1 = int(x1 * s), int(y1 * s)
    if px1 <= px0 or py1 <= py0:
        return img_u8
    out = img_u8.copy()
    yy, xx = np.mgrid[py0:py1, px0:px1]
    period = max(4.0, (px1 - px0) / float(stripes))
    mask = (((xx + yy) % period) / period) < 0.48
    a = alpha / 255.0
    sub = out[py0:py1, px0:px1, :3].astype(np.float32)
    fill = np.where(mask[:, :, None], np.array(c1, dtype=np.float32), np.array(c2, dtype=np.float32))
    out[py0:py1, px0:px1, :3] = np.clip(np.rint(sub * (1.0 - a) + fill * a), 0, 255).astype(np.uint8)
    return out
