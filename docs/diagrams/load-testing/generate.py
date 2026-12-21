"""Builds the load testing page animations.

Output: docs/public/<locale>/load-testing-<name>.svg, standalone SVGs with CSS keyframes and an embedded glyph subset
of Onest and Space Grotesk.

Run with `python -I generate.py --fonts <node_modules>`; see README.md.
"""

from __future__ import annotations

import math
import random
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
# Run with -I, which leaves the script's directory off sys.path.
sys.path.insert(0, str(HERE.parent))

from svgkit import (  # noqa: E402
    ORIGIN_CENTER,
    PUBLIC_DIR,
    Animations,
    Fonts,
    Svg,
    build,
    check_mark,
    chip,
    chip_w,
    fade,
    main,
    num,
)

# Neutral names: a cut-down copy is never presented as the original font.
FAMILIES = {"h": "LT Head", "t": "LT Text"}


def text(svg: Svg, role: str, key: str, x: float, y: float, cls: str, size: int = 22, anchor: str = "") -> str:
    a = f' text-anchor="{anchor}"' if anchor else ""
    return f'<text class="{role} {cls}" x="{num(x)}" y="{num(y)}" font-size="{size}"{a}>{svg.text(role, svg.s[key])}</text>'


def limit(svg: Svg, role: str, key: str, size: int, width: float) -> None:
    if svg.width(role, svg.s[key], size) > width:
        raise ValueError(f"{svg.name}: text too wide: {key}")


def pop(svg: Svg, at: float, gone: float) -> str:
    """A dot that pops in at `at` and stays until `gone`."""
    return svg.anim(
        [
            (max(at - 0.01, 0), "opacity:0;transform:scale(.3)"),
            (at + 0.12, "opacity:1;transform:scale(1.35)"),
            (at + 0.3, "opacity:1;transform:scale(1)"),
            (gone, "opacity:1;transform:scale(1)"),
            (gone + 0.3, "opacity:0;transform:scale(1)"),
        ],
        extra=ORIGIN_CENTER,
    )


# --- capacity: pass p99 per level of the capacity run -------------------------------------------------------------

CAP_DUR = 9.0
CAP_GONE = 8.3
LEVELS = (500, 750, 1000, 1250, 1500, 1750, 2000)
# Pass p99 of the world loop in ms per level, docs/runbooks/load-baseline.md, Results: the gate v2 capacity run of
# 2026-11-09 and the network hand-off capacity run of 2026-11-10 (which reports 1,000 to 1,500 only).
BEFORE = (1.2, 2.3, 9.1, 46.0, 268, 2337, 3844)
AFTER = {2: 5.5, 3: 24.4, 4: 304}
BUDGET_MS = 50
PLOT_X0, PLOT_X1, PLOT_TOP, PLOT_BOT = 112, 600, 120, 352
LOG_HI = math.log10(5000)


def _x(i: int) -> float:
    return PLOT_X0 + 24 + i * (PLOT_X1 - PLOT_X0 - 48) / (len(LEVELS) - 1)


def _y(ms: float) -> float:
    return PLOT_BOT - math.log10(ms) / LOG_HI * (PLOT_BOT - PLOT_TOP)


def _series(svg: Svg, points: dict[int, float], cls: str, start: float, step: float) -> str:
    out = []
    order = sorted(points)
    for k, i in enumerate(order):
        at = start + k * step
        if k:
            prev = order[k - 1]
            seg = svg.anim(fade(at, CAP_GONE, 0.25))
            out.append(
                f'<line class="seg {cls} {seg}" x1="{num(_x(prev))}" y1="{num(_y(points[prev]))}"'
                f' x2="{num(_x(i))}" y2="{num(_y(points[i]))}"/>'
            )
    for k, i in enumerate(order):
        at = start + k * step
        out.append(f'<circle class="dot {cls} {pop(svg, at, CAP_GONE)}" cx="{num(_x(i))}" cy="{num(_y(points[i]))}" r="6"/>')
    return "".join(out)


def build_capacity(svg: Svg) -> dict:
    s = svg.s
    ctx = {}
    limit(svg, "h", "heading", 24, 576)
    limit(svg, "t", "subheading", 22, 576)
    grid = []
    for ms, key in ((1, "y_1"), (10, "y_10"), (100, "y_100"), (1000, "y_1000")):
        limit(svg, "t", key, 22, PLOT_X0 - 24)
        y = _y(ms)
        grid.append(f'<line class="grid" x1="{PLOT_X0}" y1="{num(y)}" x2="{PLOT_X1}" y2="{num(y)}"/>')
        grid.append(text(svg, "t", key, PLOT_X0 - 12, y + 8, "label", anchor="end"))
    by = _y(BUDGET_MS)
    limit(svg, "t", "budget", 22, 300)
    grid.append(f'<line class="budget" x1="{PLOT_X0}" y1="{num(by)}" x2="{PLOT_X1}" y2="{num(by)}"/>')
    grid.append(text(svg, "t", "budget", PLOT_X0 + 12, by - 12, "warn"))
    labels = s["x_labels"].split("|")
    if len(labels) != len(LEVELS):
        raise ValueError("capacity: one x label per level")
    for i, label in enumerate(labels):
        if svg.width("t", label, 22) > 70:
            raise ValueError(f"capacity: x label too wide: {label}")
        grid.append(
            f'<text class="t label" x="{num(_x(i))}" y="{PLOT_BOT + 34}" font-size="22" text-anchor="middle">'
            f"{svg.text('t', label)}</text>"
        )
    limit(svg, "t", "x_title", 22, PLOT_X1 - PLOT_X0)
    grid.append(text(svg, "t", "x_title", (PLOT_X0 + PLOT_X1) / 2, PLOT_BOT + 68, "label", anchor="middle"))
    ctx["grid"] = "".join(grid)

    before = _series(svg, dict(enumerate(BEFORE)), "before", 0.4, 0.45)
    after_start = 0.4 + 0.45 * len(BEFORE) + 0.5
    after = _series(svg, AFTER, "after", after_start, 0.5)
    ctx["series"] = before + after

    # The capacity of the later run: a marker at its highest level within the budget.
    mark_at = after_start + 0.5 * len(AFTER) + 0.2
    cx = _x(3)
    marker = svg.anim(fade(mark_at, CAP_GONE, 0.3))
    limit(svg, "h", "capacity", 22, 2 * (PLOT_X1 - cx))
    value_x, value_y = cx + 14, _y(AFTER[3]) + 30
    limit(svg, "t", "value", 22, 130)
    ctx["marker"] = (
        f'<g class="{marker}"><line class="cap" x1="{num(cx)}" y1="{PLOT_TOP - 4}" x2="{num(cx)}" y2="{PLOT_BOT}"/>'
        f'<text class="h ok" x="{num(cx)}" y="{PLOT_TOP - 14}" font-size="22" text-anchor="middle">'
        f"{svg.text('h', s['capacity'])}</text>"
        f"{text(svg, 't', 'value', value_x, value_y, 'accent')}</g>"
    )

    legend = []
    ly = PLOT_BOT + 112
    for k, (cls, key) in enumerate((("before", "legend_before"), ("after", "legend_after"))):
        limit(svg, "t", key, 22, 576 - 48)
        y = ly + 34 * k
        legend.append(
            f'<line class="seg {cls}" x1="32" y1="{y - 7}" x2="64" y2="{y - 7}"/>'
            f'<circle class="dot {cls}" cx="48" cy="{y - 7}" r="5"/>'
            f"{text(svg, 't', key, 76, y, 'muted')}"
        )
    ctx["legend"] = "".join(legend)
    note_y = ly + 34 * 2 + 8
    limit(svg, "t", "note", 22, 576)
    ctx["note"] = text(svg, "t", "note", 32, note_y, "label")
    ctx["height"] = note_y + 26
    ctx["card_h"] = ctx["height"] - 1
    return ctx


# --- flow: load bots, servers, meters, gate -----------------------------------------------------------------------

FLOW_DUR = 9.0
FLOW_GONE = 8.4
PANEL_X, PANEL_W, PANEL_H = 16.5, 607, 132
HARNESS_Y, SERVER_Y = 16.5, 224.5
BOT_COLS, BOT_ROWS, BOT_X0, BOT_Y0, BOT_STEP = 8, 4, 424, 46, 24
DOWN_LANES, UP_LANE = (448, 504), 560
LANE_TOP, LANE_BOT = HARNESS_Y + PANEL_H, SERVER_Y
METER_TOP = SERVER_Y + PANEL_H
CHIP_Y = 448
PASS_BARS, PASS_X0, PASS_STEP, PASS_BASE = 10, 424, 18, SERVER_Y + 108


def _packets(svg: Svg, x: float, top: float, bot: float, cls: str, starts: list[float], up: bool) -> str:
    """Small frames travelling along a lane; each start sends one frame through it in 0.7 s."""
    out = []
    dy = bot - top - 16
    for at in starts:
        a, b = (dy, 0) if up else (0, dy)
        track = [
            (max(at - 0.01, 0), f"opacity:0;transform:translateY({num(a)}px)"),
            (at, f"opacity:1;transform:translateY({num(a)}px)"),
            (at + 0.7, f"opacity:1;transform:translateY({num(b)}px)"),
            (at + 0.75, f"opacity:0;transform:translateY({num(b)}px)"),
        ]
        out.append(
            f'<rect class="pkt {cls} {svg.anim(track, "linear")}" x="{num(x - 6)}" y="{num(top + 4)}"'
            f' width="12" height="8" rx="3"/>'
        )
    return "".join(out)


def build_flow(svg: Svg) -> dict:
    s = svg.s
    ctx = {}
    rng = random.Random(42)
    out = []
    for key, top in (("harness", HARNESS_Y), ("server", SERVER_Y)):
        out.append(f'<rect class="panel" x="{PANEL_X}" y="{top}" width="{PANEL_W}" height="{PANEL_H}" rx="14"/>')
        limit(svg, "h", f"{key}_title", 24, BOT_X0 - 52)
        out.append(text(svg, "h", f"{key}_title", 36, top + 38, "title", 24))
        for n, dy in ((1, 74), (2, 108)):
            limit(svg, "t", f"{key}_line{n}", 22, BOT_X0 - 52)
            out.append(text(svg, "t", f"{key}_line{n}", 36, top + dy, "muted"))

    # Load bots: each acts on its own schedule, so the crowd flickers instead of pulsing in unison.
    for r in range(BOT_ROWS):
        for c in range(BOT_COLS):
            appear = 0.1 + 0.015 * (r * BOT_COLS + c)
            track = [(max(appear - 0.1, 0), "opacity:0"), (appear, "opacity:.5")]
            t = 0.8 + rng.uniform(0, 0.9)
            while t + 0.5 < FLOW_GONE:
                track += [(t, "opacity:.5"), (t + 0.12, "opacity:1"), (t + 0.45, "opacity:.5")]
                t += rng.uniform(1.1, 2.2)
            track += [(FLOW_GONE, "opacity:.5"), (FLOW_GONE + 0.3, "opacity:0")]
            cx, cy = BOT_X0 + 12 + c * BOT_STEP, HARNESS_Y + BOT_Y0 + r * BOT_STEP
            out.append(f'<circle class="bot {svg.anim(track)}" cx="{cx}" cy="{num(cy)}" r="7"/>')

    # Lanes between the harness and the servers: actions down, broadcasts back up.
    for x in (*DOWN_LANES, UP_LANE):
        out.append(f'<line class="lane" x1="{x}" y1="{LANE_TOP}" x2="{x}" y2="{LANE_BOT}"/>')
    for k, x in enumerate(DOWN_LANES):
        starts = [0.7 + 0.35 * k + 0.7 * j for j in range(10)]
        out.append(_packets(svg, x, LANE_TOP, LANE_BOT, "act", starts, False))
    out.append(_packets(svg, UP_LANE, LANE_TOP, LANE_BOT, "cast", [1.0 + 0.45 * j for j in range(16)], True))
    for n, (dy, cls) in enumerate(((LANE_TOP + 32, "muted"), (LANE_TOP + 64, "label")), start=1):
        limit(svg, "t", f"wire_line{n}", 22, DOWN_LANES[0] - 52)
        out.append(text(svg, "t", f"wire_line{n}", 36, dy, cls))

    # World loop passes: bars light as passes run, well under the budget line.
    budget_y = PASS_BASE - 72
    out.append(
        f'<line class="budget" x1="{PASS_X0 - 4}" y1="{budget_y}" x2="{PASS_X0 + PASS_BARS * PASS_STEP}" y2="{budget_y}"/>'
    )
    limit(svg, "t", "pass_budget", 22, PASS_X0 - 12 - (36 + svg.width("h", s["server_title"], 24)) - 16)
    out.append(text(svg, "t", "pass_budget", PASS_X0 - 12, budget_y + 7, "warn", anchor="end"))
    for i in range(PASS_BARS):
        h = rng.uniform(10, 34)
        x = PASS_X0 + i * PASS_STEP
        track = [(0, "opacity:.25")]
        t = 1.0 + i * 0.12
        while t + 0.4 < FLOW_GONE:
            track += [(t, "opacity:.25"), (t + 0.06, "opacity:1"), (t + 0.3, "opacity:.25")]
            t += 1.2
        out.append(
            f'<rect class="pass {svg.anim(track)}" x="{x}" y="{num(PASS_BASE - h)}" width="12" height="{num(h)}" rx="3"/>'
        )

    # Meters to Prometheus, then the report and the gate; the meter lane lands on the Prometheus chip.
    keys = ("prometheus", "report", "gate")
    widths = [chip_w(svg, k, False) for k in keys]
    gap, check_w = 44, 24
    x = (640 - (sum(widths) + 2 * gap + check_w)) / 2
    if x < 36:
        raise ValueError("flow: chips too wide")
    centres = []
    for w in widths:
        centres.append(x + w / 2)
        x += w + gap
    lane_x = centres[0]
    out.append(f'<line class="lane" x1="{num(lane_x)}" y1="{METER_TOP}" x2="{num(lane_x)}" y2="{CHIP_Y - 17}"/>')
    meter_starts = [1.5, 3.0, 4.5]
    out.append(_packets(svg, lane_x, METER_TOP, CHIP_Y - 17, "meter", meter_starts, False))
    limit(svg, "t", "meters", 22, 604 - lane_x - 16)
    out.append(text(svg, "t", "meters", lane_x + 16, METER_TOP + 42, "label"))

    glow = svg.anim(
        [(0, "opacity:0")]
        + [(t, o) for at in meter_starts for t, o in ((at + 0.7, "opacity:0"), (at + 0.8, "opacity:1"), (at + 1.2, "opacity:0"))]
    )
    out.append(chip(svg, "prometheus", "base", centres[0], CHIP_Y, ""))
    w0 = widths[0]
    out.append(
        f'<rect class="chipglow {glow}" x="{num(centres[0] - w0 / 2)}" y="{CHIP_Y - 17}" width="{w0}" height="34" rx="17"/>'
    )
    report_at, gate_at = 6.0, 6.7
    for k, (key, kind, at) in enumerate((("report", "accent", report_at), ("gate", "ok", gate_at)), start=1):
        x0 = centres[k - 1] + widths[k - 1] / 2 + 8
        x1 = centres[k] - widths[k] / 2 - 8
        cls = svg.anim(fade(at, FLOW_GONE, 0.25))
        arrow = f'<path class="arrow" d="M{num(x0)} {CHIP_Y}H{num(x1)}M{num(x1 - 7)} {CHIP_Y - 6}L{num(x1)} {CHIP_Y}L{num(x1 - 7)} {CHIP_Y + 6}"/>'
        extra = check_mark(centres[k] + widths[k] / 2 + 6, CHIP_Y + 2) if key == "gate" else ""
        out.append(f'<g class="{cls}">{arrow}{chip(svg, key, kind, centres[k], CHIP_Y, "")}{extra}</g>')
    ctx["body"] = "".join(out)
    ctx["height"] = CHIP_Y + 17 + 24
    ctx["card_h"] = ctx["height"] - 1
    return ctx


# --- driver ------------------------------------------------------------------------------------------------------

ANIMATIONS: Animations = {
    "capacity": (CAP_DUR, build_capacity, 7.5),
    "flow": (FLOW_DUR, build_flow, 7.6),
}


def render(fonts: Fonts) -> dict[Path, bytes]:
    return build(HERE, ANIMATIONS, fonts, lambda locale, name: PUBLIC_DIR / locale / f"load-testing-{name}.svg")


if __name__ == "__main__":
    sys.exit(main(__doc__.splitlines()[0], FAMILIES, render))
