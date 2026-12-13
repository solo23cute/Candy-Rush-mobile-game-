import random, math

HALF_W = 8.0
BALL_R = 0.9
MARGIN = 5.7
LANES = (-5.3, 0.0, 5.3)
HIT_R = {
    "FENCE": 1.72, "MACARON": 1.02, "LOLLIPOP": 0.95, "CHOCOLATE": 1.45,
    "CITRUS": 0.98, "CLOUD": 1.05, "BAR": 1.60, "DONUT": 1.38,
    "PEPPERMINT": 1.25, "GUMMY_BEAR": 1.10,
}
KINDS = list(HIT_R)


def free_lane_width(blockers):
    blocked = sorted((bx - (br + BALL_R * 0.9), bx + (br + BALL_R * 0.9)) for bx, br in blockers)
    cursor = -HALF_W
    best = 0.0
    for a, b in blocked:
        if a > cursor:
            best = max(best, a - cursor)
        cursor = max(cursor, b)
    return max(best, HALF_W - cursor)


def free_spot(blockers, avoid_x, gap):
    for _ in range(14):
        x = random.uniform(-MARGIN, MARGIN)
        if any(abs(bx - x) <= gap for bx, _ in blockers):
            continue
        if avoid_x is not None and abs(avoid_x - x) <= 3.0:
            continue
        return x
    return None


def segments(cfg, n, d):
    total = 0
    for i in range(n):
        if cfg["rest"] and i % 3 == 2:
            continue
        avoid_x = None
        if random.random() <= 0.45:
            avoid_x = 0.0 if random.random() < 0.65 else random.choice(LANES)
        if avoid_x is None and (i == 2 or i % 2 == 0):
            avoid_x = random.choice(LANES)
        count = 1
        if random.random() < 0.35 + d * 0.45:
            count += 1
        if random.random() < d * 0.35:
            count += 1
        blockers = []
        placed = 0
        for _ in range(count):
            x = free_spot(blockers, avoid_x, cfg["gap"])
            if x is None:
                break
            kind = random.choice(KINDS)
            blockers.append((x, HIT_R[kind]))
            placed += 1
        while placed > 1 and free_lane_width(blockers) < cfg["lane"]:
            blockers.pop()
            placed -= 1
        total += placed
    return total / n


BASE = dict(rest=False, gap=3.5, lane=2.4, z=5.0)
CUR = dict(rest=True, gap=3.8, lane=2.6, z=7.0)


def measure(cfg, seeds, n, d):
    vals = []
    for s in range(seeds):
        random.seed(1000 + s)
        vals.append(segments(cfg, n, d))
    return sum(vals) / len(vals)


print("difficulty | baseline | current | ratio")
for d in (0.0, 0.25, 0.5, 0.75, 1.0):
    b = measure(BASE, 8, 3000, d)
    c = measure(CUR, 8, 3000, d)
    print(f"{d:4.2f} | {b:.3f} | {c:.3f} | {c / b:.3f}")

print()
print("fine search: gap lane | d=0.0 d=0.5 d=1.0 | mean drop")
base = {d: measure(BASE, 8, 3000, d) for d in (0.0, 0.5, 1.0)}
for gap in (3.5, 3.6, 3.8, 4.0, 4.2):
    for lane in (2.4, 2.6, 2.8):
        cfg = dict(rest=True, gap=gap, lane=lane, z=7.0)
        rs = [measure(cfg, 8, 3000, d) / base[d] for d in (0.0, 0.5, 1.0)]
        mean = sum(rs) / len(rs)
        print(
            f"gap {gap:3.1f} lane {lane:3.1f} | "
            + " ".join(f"{r:.3f}" for r in rs)
            + f" | {mean:.3f} -> drop {100 * (1 - mean):.1f}%"
        )
