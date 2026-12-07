"""Check contrast for the built-in Moss and Violet palettes."""

from pathlib import Path
import re

root = Path(__file__).resolve().parents[1]
src = (root / "app/src/main/java/dev/timekind/clock/Appearance.kt").read_text()
blocks = {}
for m in re.finditer(
    r"private val (\w+): ColorScheme by lazy \{\s*(?:light|dark)ColorScheme\((.*?)\n    \)",
    src,
    re.S,
):
    name, body = m.group(1), m.group(2)
    roles = {
        k: int(v, 16)
        for k, v in re.findall(r"(\w+) = Color\(0xFF([0-9A-Fa-f]{6})\)", body)
    }
    blocks[name] = roles
assert len(blocks) == 4, blocks.keys()


def lin(c):
    v = c / 255
    return v / 12.92 if v <= 0.04045 else ((v + 0.055) / 1.055) ** 2.4


def lum(h):
    return (
        0.2126 * lin((h >> 16) & 255)
        + 0.7152 * lin((h >> 8) & 255)
        + 0.0722 * lin(h & 255)
    )


def cr(a, b):
    la, lb = lum(a), lum(b)
    if la < lb:
        la, lb = lb, la
    return (la + 0.05) / (lb + 0.05)


surfaces = [
    "surface",
    "surfaceDim",
    "surfaceBright",
    "surfaceContainerLowest",
    "surfaceContainerLow",
    "surfaceContainer",
    "surfaceContainerHigh",
    "surfaceContainerHighest",
    "surfaceVariant",
]
pairs = [
    ("onPrimary", "primary"),
    ("onPrimaryContainer", "primaryContainer"),
    ("onSecondary", "secondary"),
    ("onSecondaryContainer", "secondaryContainer"),
    ("onTertiary", "tertiary"),
    ("onTertiaryContainer", "tertiaryContainer"),
    ("onError", "error"),
    ("onErrorContainer", "errorContainer"),
    ("inverseOnSurface", "inverseSurface"),
    ("onBackground", "background"),
    ("onSurface", "surface"),
    ("onSurfaceVariant", "surfaceVariant"),
    ("onPrimaryFixed", "primaryFixed"),
    ("onPrimaryFixedVariant", "primaryFixed"),
    ("onPrimaryFixed", "primaryFixedDim"),
    ("onSecondaryFixed", "secondaryFixed"),
    ("onSecondaryFixedVariant", "secondaryFixed"),
    ("onTertiaryFixed", "tertiaryFixed"),
    ("onTertiaryFixedVariant", "tertiaryFixed"),
    ("primary", "surface"),
    ("primary", "secondaryContainer"),
    ("tertiary", "surface"),
    ("outline", "surface"),
]
for s in surfaces:
    pairs.append(("onSurface", s))
    pairs.append(("onSurfaceVariant", s))
for s in [
    "surface",
    "surfaceDim",
    "surfaceContainer",
    "surfaceContainerHigh",
    "surfaceContainerHighest",
]:
    pairs.append(("outline", s))
overall = 99
failures = []
for name, roles in blocks.items():
    fails = []
    for a, b in pairs:
        if a not in roles or b not in roles:
            fails.append(f"MISSING {a}/{b}")
            continue
        v = cr(roles[a], roles[b])
        overall = min(overall, v)
        if v < 4.5:
            fails.append(f"{a}/{b}={v:.2f}")
    failures.extend(f"{name}: {failure}" for failure in fails)
    print(f"{name}: {'OK' if not fails else '; '.join(fails)}")
if failures:
    raise SystemExit(1)
print(f"min contrast all checks: {overall:.2f}")
