"""Simulate the obstacle spawner with the values it reads from the game code.

Nothing in here copies a spacing value or an obstacle count. The numbers come
from app/src/main/java/com/example/data/GameCatalog.kt (PhysicsConfig) and
app/src/main/java/com/example/engine/CandyRushEngine.kt (addObstacles and its
helpers). When the game changes, the simulation follows, and a missing or
unreadable value stops the script with a clear error.

Usage:
    python3 tools/spawn_sim.py                 # current code vs the old spacing
    python3 tools/spawn_sim.py --rev e13425f   # use commit e13425f as the baseline
"""

import random
import re
import subprocess
import sys

CATALOG = "app/src/main/java/com/example/data/GameCatalog.kt"
ENGINE = "app/src/main/java/com/example/engine/CandyRushEngine.kt"
BASE_REV = "e13425f"  # the last commit before the obstacles were spread out
SEEDS = 8
SEGMENTS = 3000


def fail(what):
    sys.exit(f"spawn_sim: cannot read {what} from the game code. Update the parser.")


def need(pattern, text, what, flags=0):
    match = re.search(pattern, text, flags)
    if not match:
        fail(what)
    return match


def slice_between(text, start, end, what):
    a = text.find(start)
    if a < 0:
        fail(what + " (start marker)")
    b = text.find(end, a)
    if b < 0:
        fail(what + " (end marker)")
    return text[a:b]


def read_rev(rev, path):
    if rev is None:
        with open(path, encoding="utf-8") as fh:
            return fh.read()
    return subprocess.run(
        ["git", "show", f"{rev}:{path}"], capture_output=True, text=True, check=True
    ).stdout


def parse_physics(catalog):
    raw = {}
    for line in catalog.splitlines():
        m = re.match(r"\s*const val (\w+)\s*=\s*(.+)$", line)
        if m:
            raw[m.group(1)] = m.group(2).split("//")[0].strip()
    values = {}
    for _ in range(len(raw) + 1):
        for name, expr in raw.items():
            if name in values:
                continue
            text = re.sub(r"\b(\d+(?:\.\d+)?)f\b", r"\1", expr)
            try:
                values[name] = float(eval(text, {"__builtins__": {}}, dict(values)))
            except Exception:
                pass
    for name in ("HALF_W", "BALL_R", "SEG_LEN", "MAX_SPEED", "SPAWN_MARGIN", "SPAWN_GAP", "SPAWN_LANE", "SPAWN_Z_RANGE"):
        if name not in values:
            fail(f"PhysicsConfig.{name}")
    return values


def kotlin_if_conditions(expression):
    """Return Kotlin if-condition bodies, respecting nested function-call parentheses."""
    conditions = []
    cursor = 0
    while True:
        start = expression.find("if (", cursor)
        if start < 0:
            break
        open_paren = start + 3
        depth = 0
        end = open_paren
        while end < len(expression):
            if expression[end] == "(":
                depth += 1
            elif expression[end] == ")":
                depth -= 1
                if depth == 0:
                    break
            end += 1
        if end >= len(expression):
            fail("a balanced Kotlin if condition")
        conditions.append(expression[open_paren + 1:end])
        cursor = end + 1
    return conditions


def parse_engine(engine, catalog=""):
    body = slice_between(engine, "private fun addObstacles(", "private fun freeSpot(", "addObstacles")
    spot = slice_between(engine, "private fun freeSpot(", "private fun freeLaneWidth(", "freeSpot")
    lane = engine[engine.find("private fun freeLaneWidth("):]
    if not lane:
        fail("freeLaneWidth")

    diff_line = need(r"val diff = \(score / ([\d.]+)f\)", body, "the difficulty scale").group(1)

    rest = re.search(r"segIndex % (\d+) == (\d+)", body)
    rest_mod = int(rest.group(1)) if rest else 0
    rest_off = int(rest.group(2)) if rest else -1
    opening = re.search(r"segIndex < (\d+)", body)
    clear_first = int(opening.group(1)) if opening else 0

    count_text = slice_between(body, "val count =", "val blockers", "the obstacle count")
    count_terms = kotlin_if_conditions(count_text)
    if not count_terms:
        fail("the obstacle count terms")

    radii = {
        kind: float(hit)
        for kind, hit in re.findall(r"ObstacleKind\.(\w+) -> ([\d.]+)f to [\d.]+f", body)
    }
    if not radii:
        fail("the obstacle hit radii")

    pools = {}
    pool_at = body.find("val pool =")
    if pool_at < 0:
        fail("the obstacle pool")
    pool_text = body[pool_at:]
    starts = [m.end() for m in re.finditer(r"arrayOf\(", pool_text)]
    if len(starts) < 2:
        fail("the two obstacle pools")
    names = ("rainbow", "normal")
    for name, start in zip(names, starts[:2]):
        depth, i = 1, start
        while depth and i < len(pool_text):
            if pool_text[i] == "(":
                depth += 1
            elif pool_text[i] == ")":
                depth -= 1
            i += 1
        pools[name] = re.findall(r"ObstacleKind\.(\w+)", pool_text[start:i])
        if not pools[name]:
            fail(f"the {name} obstacle pool")

    tries = int(need(r"for \(i in 0 until (\d+)\)", spot, "the free spot tries").group(1))
    avoid = float(need(r"abs\(avoidX - x\) <= ([\d.]+)f", spot, "the avoid lane width").group(1))
    lane_factor = float(
        need(r"PhysicsConfig\.BALL_R \* ([\d.]+)f", lane, "the ball clearance factor").group(1)
    )
    trim_floor = int(need(r"while \(seg\.obstacles\.size > (\d+)", body, "the trim floor").group(1))

    lane_match = re.search(r"val laneOptions = floatArrayOf\(([^)]+)\)", engine)
    if not lane_match and "val laneOptions = PhysicsConfig.RUNNER_LANE_CENTERS" in engine:
        lane_match = need(
            r"val RUNNER_LANE_CENTERS = floatArrayOf\(([^)]+)\)",
            catalog,
            "the shared seven-lane center positions",
        )
    if not lane_match:
        fail("the lane options")
    lanes = [float(v) for v in lane_match.group(1).replace("f", "").split(",")]
    booster_chance = float(
        need(r"if \(Random\.nextFloat\(\) <= ([\d.]+)f\) \{\s*\n\s*val bx", engine, "the booster chance").group(1)
    )
    booster_center = float(
        need(r"val bx = if \(Random\.nextFloat\(\) < ([\d.]+)f\)", engine, "the booster lane chance").group(1)
    )
    powerup_odd = re.search(r"if \(segIndex == \d+ \|\| segIndex % (\d+) == 0\)", engine)
    # The current engine emits one deterministic dish power-up per segment;
    # older revisions gated power-ups behind an explicit segment cadence.
    powerup_mod = int(powerup_odd.group(1)) if powerup_odd else 1
    powerup_gap = float(
        need(r"laneOptions\.filter\s*\{\s*abs\(it\s*-\s*avoidX\)\s*>\s*([\d.]+)f", engine, "the power-up lane filter").group(1)
    )

    return {
        "diff_div": float(diff_line),
        "rest_mod": rest_mod,
        "rest_off": rest_off,
        "clear_first": clear_first,
        "count_terms": count_terms,
        "count_text": count_text,
        "radii": radii,
        "pools": pools,
        "tries": tries,
        "avoid": avoid,
        "lane_factor": lane_factor,
        "trim_floor": trim_floor,
        "lanes": lanes,
        "booster_chance": booster_chance,
        "booster_center": booster_center,
        "powerup_mod": powerup_mod,
        "powerup_gap": powerup_gap,
    }


def read_spawner(rev):
    catalog = read_rev(rev, CATALOG)
    physics = parse_physics(catalog)
    engine = parse_engine(read_rev(rev, ENGINE), catalog)
    engine["physics"] = physics
    return engine


def free_lane_width(blockers, physics, factor):
    cleared = []
    for bx, br in blockers:
        reach = br + physics["BALL_R"] * factor
        cleared.append((bx - reach, bx + reach))
    cleared.sort()
    cursor = -physics["HALF_W"]
    best = 0.0
    for a, b in cleared:
        if a > cursor:
            best = max(best, a - cursor)
        cursor = max(cursor, b)
    return max(best, physics["HALF_W"] - cursor)


def count_for(seg, diff):
    """Evaluate Kotlin if-expressions while preserving nested function calls."""
    body = seg["count_text"].split("=", 1)[1]
    cursor = 0
    pieces = []
    while True:
        start = body.find("if (", cursor)
        if start < 0:
            pieces.append(body[cursor:])
            break
        pieces.append(body[cursor:start])
        open_paren = start + 3
        depth = 0
        end = open_paren
        while end < len(body):
            if body[end] == "(":
                depth += 1
            elif body[end] == ")":
                depth -= 1
                if depth == 0:
                    break
            end += 1
        if end >= len(body):
            fail("a balanced Kotlin count condition")
        condition = body[open_paren + 1:end]
        condition = re.sub(r"Random\.nextFloat\(\)", "random.random()", condition)
        condition = re.sub(r"\b(\d+(?:\.\d+)?)f\b", r"\1", condition)
        condition = condition.replace("&&", "and").replace("||", "or")
        tail = body[end + 1:]
        after = re.match(r"\s*1\s+else\s+0", tail)
        if not after:
            fail("the Kotlin count if/else expression")
        pieces.append("(1 if (" + condition + ") else 0)")
        cursor = end + 1 + after.end()
    text = "".join(pieces)
    text = re.sub(r"\b(\d+(?:\.\d+)?)f\b", r"\1", text)
    return int(eval("(" + text.replace("\n", " ") + ")", {"__builtins__": {}, "random": random}, {"diff": diff}))


def simulate(seg, diff, segments=SEGMENTS, seed=0):
    random.seed(seed)
    physics = seg["physics"]

    def rand(a, b):
        return a + random.random() * (b - a)

    total = 0
    for i in range(segments):
        if i < seg.get("clear_first", 0):
            continue
        if seg["rest_mod"] and i % seg["rest_mod"] == seg["rest_off"]:
            continue
        avoid_x = None
        if random.random() <= seg["booster_chance"]:
            avoid_x = 0.0 if random.random() < seg["booster_center"] else random.choice(seg["lanes"])
        if avoid_x is None and (i % seg["powerup_mod"] == 0):
            choices = [ln for ln in seg["lanes"] if abs(ln - avoid_x) > seg["powerup_gap"]] if avoid_x is not None else seg["lanes"]
            avoid_x = random.choice(choices)
        count = count_for(seg, diff)
        pool = seg["pools"]["rainbow" if seg.get("rainbow") else "normal"]
        blockers = []
        placed = 0
        for _ in range(count):
            spot = None
            for _ in range(seg["tries"]):
                x = rand(-physics["SPAWN_MARGIN"], physics["SPAWN_MARGIN"])
                if any(abs(bx - x) <= physics["SPAWN_GAP"] for bx, _ in blockers):
                    continue
                if avoid_x is not None and abs(avoid_x - x) <= seg["avoid"]:
                    continue
                spot = x
                break
            if spot is None:
                break
            kind = random.choice(pool)
            rand(-physics["SPAWN_Z_RANGE"], physics["SPAWN_Z_RANGE"])
            blockers.append((spot, seg["radii"][kind]))
            placed += 1
        while placed > seg["trim_floor"] and free_lane_width(blockers, physics, seg["lane_factor"]) < physics["SPAWN_LANE"]:
            blockers.pop()
            placed -= 1
        total += placed
    return total / segments


def measure(seg, diff):
    return sum(simulate(seg, diff, seed=1000 + s) for s in range(SEEDS)) / SEEDS


def worst_case_reaction_seconds(seg):
    """Conservative travel time between obstacle rows at maximum runner speed."""
    p = seg["physics"]
    # The active row pattern is every second segment when the odd segment is clear.
    row_gap = 2 if (seg["rest_mod"], seg["rest_off"]) == (2, 1) else 1
    collision_clearance = 2 * max(seg["radii"].values()) + 2 * p["BALL_R"]
    clear_distance = max(
        0.0,
        row_gap * p["SEG_LEN"] - 2 * p["SPAWN_Z_RANGE"] - collision_clearance,
    )
    return clear_distance / p["MAX_SPEED"]


def describe(name, seg):
    p = seg["physics"]
    rest = f"one clear segment in {seg['rest_mod']}" if seg["rest_mod"] else "no clear segment"
    print(f"{name}: side gap {p['SPAWN_GAP']}, clear lane {p['SPAWN_LANE']}, "
          f"track spread {p['SPAWN_Z_RANGE']}, margin {p['SPAWN_MARGIN']}, {rest}")
    print(f"  count terms: {seg['count_terms']}, difficulty scale {seg['diff_div']}")


def main():
    rev = BASE_REV
    if "--rev" in sys.argv:
        rev = sys.argv[sys.argv.index("--rev") + 1]
    print("values read from the game code")
    describe(f"before (commit {rev})", read_spawner(rev))
    describe("now (working tree)", read_spawner(None))

    base = read_spawner(rev)
    now = read_spawner(None)
    reaction = worst_case_reaction_seconds(now)
    print(f"  worst-case obstacle reaction window at max speed: {reaction:.3f}s")
    if reaction < 0.45:
        fail("a minimum 0.45-second obstacle reaction window")
    print()
    print("difficulty | before | now | drop")
    drops = []
    for d in (0.0, 0.25, 0.5, 0.75, 1.0):
        before = measure(base, d)
        after = measure(now, d)
        drop = 100 * (1 - after / before)
        drops.append(drop)
        print(f"{d:4.2f} | {before:.3f} | {after:.3f} | {drop:.1f}%")
    print(f"mean drop {sum(drops) / len(drops):.1f}% over {SEGMENTS} segments x {SEEDS} seeds")


if __name__ == "__main__":
    main()
