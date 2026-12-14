"""Renders the menu's icons from Lucide (ISC licence) to white PNGs at several sizes.

The game picks the size closest to what is drawn, so thin lines stay sharp from small to large GUI scales.

Usage: python3 make_icons.py <lucide-vue-next/dist/esm/icons> <output folder>
The output is committed, so this only needs to run when icons change.
"""
import re
import sys
from pathlib import Path

import cairosvg

ICONS = {
    "fps": "gauge", "cps": "mouse-pointer-click", "coords": "map-pin", "armor": "shield",
    "keystrokes": "keyboard", "clock": "clock", "zoom": "zoom-in", "sprint": "rabbit",
    "sneak": "chevrons-down", "fullbright": "sun", "clear_glass": "square-dashed", "low_fire": "flame",
    "settings": "settings", "back": "chevron-left", "search": "search", "close": "x", "move": "move",
    "profile": "user", "plus": "plus", "trash": "trash-2", "reset": "rotate-ccw", "check": "check",
    "all": "layout-grid", "new": "sparkles",
    "potions": "flask-conical", "speed": "wind", "ping": "wifi", "memory": "memory-stick", "biome": "trees",
    "crosshair": "crosshair", "fps_saver": "zap", "background_fps": "moon", "title_screen": "monitor",
    "palette": "palette", "singleplayer": "gamepad-2", "multiplayer": "users", "quit": "power",
    "classic": "layout-template", "keybind": "keyboard", "bell": "bell",
    "compass": "compass", "day": "calendar-days", "durability": "pickaxe", "waypoints": "map-pinned",
    "host": "globe", "flag": "flag",
    "reach": "ruler", "combo": "swords", "session": "timer", "light": "lightbulb", "server": "server",
    "players": "users-round", "items": "package", "target": "scan-eye", "play": "play",
    "advancements": "trophy", "stats": "chart-column", "social": "contact", "lan": "share-2",
    "world": "earth", "disconnect": "log-out", "hud": "layout-dashboard", "link": "link",
}

SIZES = (16, 24, 32, 48, 64, 96)
BLUR = '{"texture": {"blur": true}}\n'

source, out = Path(sys.argv[1]), Path(sys.argv[2])
out.mkdir(parents=True, exist_ok=True)
for old in out.glob("*.png*"):
    old.unlink()


def write(svg: str, name: str) -> None:
    for size in SIZES:
        target = out / f"{name}_{size}.png"
        cairosvg.svg2png(bytestring=svg.encode(), write_to=str(target), output_width=size, output_height=size)
        (out / f"{name}_{size}.png.mcmeta").write_text(BLUR)


for name, lucide in ICONS.items():
    js = (source / f"{lucide}.js").read_text()
    parts = []
    for tag, attrs in re.findall(r'\[\s*"(\w+)",\s*\{([^}]*)\}\s*\]', js):
        pairs = re.findall(r'(\w+):\s*"([^"]*)"', attrs)
        parts.append(f"<{tag} " + " ".join(f'{k}="{v}"' for k, v in pairs if k != "key") + "/>")
    svg = (
        '<svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24" fill="none" '
        'stroke="#ffffff" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">' + "".join(parts) + "</svg>"
    )
    if not parts:
        raise SystemExit(f"no shapes found in {lucide}")
    write(svg, name)

# The Kestrel mark, the same shape as the launcher's logo.
mark = (
    '<svg xmlns="http://www.w3.org/2000/svg" viewBox="64 64 896 896">'
    '<rect x="64" y="64" width="896" height="896" rx="200" fill="#f07b2a"/>'
    '<path d="M232 560 L512 300 L792 560 L652 520 L512 740 L372 520 Z" fill="#fffaf3"/>'
    '<path d="M512 300 L572 520 L512 740 L452 520 Z" fill="#f6c79c"/></svg>'
)
write(mark, "kestrel")
cairosvg.svg2png(bytestring=mark.encode(), write_to=str(out.parent.parent.parent / "icon.png"), output_width=128, output_height=128)
print(f"wrote {len(ICONS) + 1} icons")
