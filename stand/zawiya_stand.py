"""
Zawiya prayer stand
A small arched niche your phone leans into while you pray.

Make the files:      pip install build123d
                     python zawiya_stand.py
Change something:    python zawiya_stand.py phone_w=78 lean=18
Every size below can be changed that way. All of them are in millimetres or degrees.

By Tshkeel Labs, tshkeellabs.com. MIT, like the rest of Zawiya.
"""
import sys
from math import cos, pi, radians, sin, sqrt

from build123d import *

SIZES = dict(
    # your phone, with its case on
    phone_w=82.0,        # widest phone that has to fit
    phone_t=14.0,        # thickest phone that has to fit
    # how it stands
    lean=20.0,           # how far the phone leans back, in degrees
    lift=16.0,           # height of the shelf at the back. 34 leaves room for a straight cable
    height=176.0,        # from the shelf to the point of the arch, along the lean
    reach=112.0,         # how far the base reaches behind the phone. Longer is harder to tip
    # the sticker
    sticker=25.0,        # its diameter
    sticker_low=70.0,    # lowest and highest place for its middle, above the shelf
    sticker_high=130.0,
    # how it prints
    line=0.42,           # width of one printed line. Every wall is a whole number of these
    rubber=10.0,         # rubber feet, their diameter. 0 leaves them out
)
for a in sys.argv[1:]:
    name, value = a.split("=")
    if name not in SIZES:
        sys.exit(f"There is no size called {name}. Pick from: {', '.join(SIZES)}")
    SIZES[name] = float(value)
s = type("Sizes", (), SIZES)

# ---- worked out from the sizes above ----------------------------------------------------------
C, S = cos(radians(s.lean)), sin(radians(s.lean))
K = 0.85                                 # how the arch curves: its radius over its width, as in the app
wall = 6 * s.line                        # the two cheeks
pier = 17 * s.line                       # the two back legs, thick so they stand firm while printing
lip_t = 8 * s.line                       # the lip that stops the phone sliding off
lip_h = 6.0
gap = 36.0                               # open middle, for the cable and the bottom of the screen
floor = 2.0
frame = 13 * s.line                      # the rim round the big arch
groove = 9.0                             # the groove inside it
rail = 5 * s.line                        # edges and ribs behind the middle arch
rib = 3 * s.line
clear = 1.5                              # room on each side of the widest phone
# depths into the back, counted in lines, squared up for the lean
h = s.line * C
FRAME, MIDDLE, SKIN, STEP = 16 * h, 8 * h, 3 * h, 5 * h

width = s.phone_w + 2 * clear + 2 * wall
front = -((s.phone_t + 0.8) * C + lip_t)


def rise(w, r):
    """How tall the head of an arch is, from where it starts to curve."""
    return r * sqrt(2) - r + w / 2


def arch(w, r, base, top, x=0.0, tip=0.0):
    """A pointed arch. It curves in until it leans 45 degrees, then runs straight to the point,
    so every arched opening can print without support."""
    c, q = r - w / 2, r / sqrt(2)
    spring, hx = top - rise(w, r), q - c
    mx, my = r * cos(pi / 8) - c, r * sin(pi / 8)
    with BuildSketch() as sk:
        with BuildLine():
            Polyline((x - w / 2, spring), (x - w / 2, base), (x + w / 2, base), (x + w / 2, spring))
            ThreePointArc((x + w / 2, spring), (x + mx, spring + my), (x + hx, spring + q))
            Polyline((x + hx, spring + q), (x, top), (x - hx, spring + q))
            ThreePointArc((x - hx, spring + q), (x - mx, spring + my), (x - w / 2, spring))
        make_face()
        if tip:
            fillet(sk.vertices().sort_by(Axis.Y)[-1], tip)
    return sk.sketch


def soften(part, size, edges):
    """Take the sharpness off some edges. If the shape can't take it, leave them."""
    for d in (size, size / 2):
        try:
            return chamfer(edges, d)
        except Exception:
            continue
    print("left some edges sharp")
    return part


# The phone's back lies on this plane: across, up along the lean, and out towards you.
lean = Plane(origin=(0, 0, s.lift), x_dir=(1, 0, 0), z_dir=(0, -C, S))
side = Plane(origin=(0, 0, 0), x_dir=(0, 1, 0), z_dir=(1, 0, 0))
under = -(s.lift + 15) / C


def on_lean(sketch, a, b):
    return extrude(lean.offset(a) * sketch, amount=b - a)


# ---- the back: three arches, one inside the other ----------------------------------------------
R = K * width
big = arch(width, R, under, s.height, tip=2)
niche = on_lean(big, -FRAME, 0)
niche = soften(niche, 0.8, [e for e in niche.edges() if abs(lean.to_local_coords(e.center()).Z) < 1e-3
                            and lean.to_local_coords(e.center()).Y > under / 2])

def ring(inset, base):
    """The big arch again, drawn smaller by the same amount all round."""
    return arch(width - 2 * inset, R - inset, base, s.height - inset * sqrt(2))


middle = ring(frame + groove, under)                           # wide, so the phone doesn't rock when you tap its edge
niche -= on_lean(ring(frame, 12) - middle, -STEP, 1)           # the groove between the arches, seen from the front
niche -= on_lean(ring(frame, under), -FRAME - 1, -MIDDLE)      # the hollow behind them

# Behind the middle arch the plastic is only three lines thick, so the phone can read the sticker.
# The sticker's own little niche is drawn there by two thin ribs that rise from the door and meet
# in a point, with a notch every centimetre.
tw = s.sticker + 2
track_top = s.sticker_high + rise(tw, K * tw) + 0.5
track = arch(tw + 2 * rib, K * tw + rib, 25, track_top + rib * sqrt(2)) - arch(tw, K * tw, 25, track_top)
doorway = arch(28 + 2 * rail, K * 28 + rail, under, 44 + rail * sqrt(2))
niche -= on_lean(ring(frame + groove + rail, 14) - track - doorway, -FRAME - 1, -SKIN)
z = s.sticker_low
while z <= s.sticker_high + 0.01:
    for sx in (-1, 1):
        niche -= on_lean(Pos(sx * (tw / 2 + rib / 2), z) * Rectangle(rib + 1, 0.9), -MIDDLE - 1, -MIDDLE + 1)
    z += 10

# the door at the bottom, where the cable goes through
niche -= on_lean(arch(28, K * 28, under, 44), -FRAME - 1, 20)

# ---- the sides: one arch each, the back leg on one half and the cheek on the other --------------
# Its point meets the back right where the big arch starts to curve, whatever the lean.
side_top = s.lift + (s.height - rise(width, R)) * C
mid_y = (side_top - s.lift) * S / C + 5.4
back = 2 * mid_y - front                 # where the back legs stand
end = max(s.reach, back + 6)             # where the floor ends
depth = back - front
r = min(K, ((side_top - 8) / depth - 0.5) / (sqrt(2) - 1)) * depth      # rounder if the legs stand far back
outline = arch(depth, r, -5, side_top, mid_y, tip=1.5)
ahead = Polygon((-300, -80), ((-80 - s.lift) * S / C, -80), (300 * S / C, 300 + s.lift), (-300, 300 + s.lift), align=None)
leg_w = 10.0
opening = arch(depth - 2 * leg_w, r - leg_w, floor, side_top - leg_w * sqrt(2), mid_y)


def flank(sx):
    x = -width / 2 if sx < 0 else width / 2 - wall
    cheek = extrude(side.offset(x) * (outline & Pos(2, 0) * ahead), amount=wall)      # 2 mm into the back
    cheek = soften(cheek, 0.8, [e for e in cheek.edges() if min(abs(e.center().X - x), abs(e.center().X - x - wall)) < 1e-3
                                and e.center().Z > 5 and e.center().Y < e.center().Z * S / C - s.lift * S / C - 0.5])
    x = -width / 2 if sx < 0 else width / 2 - pier
    leg = extrude(side.offset(x) * (outline - opening - Pos(7 * s.line, 0) * ahead), amount=pier)   # starts behind the groove
    leg = soften(leg, 0.8, [e for e in leg.edges() if min(abs(e.center().X - x), abs(e.center().X - x - pier)) < 1e-3
                            and e.center().Z > floor + 1 and e.center().Y > e.center().Z * S / C - s.lift * S / C + FRAME / C + 3])
    return cheek + leg


# ---- the shelf and its lip, in two halves with the middle open -----------------------------------
t = s.phone_t + 0.8
lip_top = s.lift + t * S + lip_h * C
shelf = Polygon((front - 5, -5), (3, -5), (3, s.lift - 1), (0, s.lift), (-t * C, s.lift + t * S),
                (-t * C + lip_h * S, lip_top), (front - 5, lip_top), align=None) & outline


def shelf_half(sx):
    w = (width - gap) / 2
    x = -width / 2 if sx < 0 else gap / 2
    inner = -gap / 2 if sx < 0 else gap / 2
    p = extrude(side.offset(x) * shelf, amount=w)
    blind = arch(13, K * 13, floor + 1.6, lip_top - 4.5, x=sx * (gap / 2 + w / 2 - 0.5))      # a small blind arch on the front
    p -= extrude(Plane(origin=(0, front - 5, 0), x_dir=(1, 0, 0), z_dir=(0, -1, 0)) * blind, amount=-(5 + 1.4))
    p = fillet([e for e in p.edges() if abs(e.center().X - inner) < 1e-3 and e.center().Y < front + 3 and e.length > 5], 2.5)
    return soften(p, 0.8, [e for e in p.edges() if e.center().Z > lip_top - 1e-3])


# ---- the floor, with an arch cut out of it -------------------------------------------------------
hw = width - 2 * 10
slab = Pos(0, (front + end) / 2) * Rectangle(width, end - front) - arch(hw, K * hw, 5, end - 11, tip=2)
base = extrude(slab, amount=floor)

stand = niche + flank(-1) + flank(1) + shelf_half(-1) + shelf_half(1) + base

# round the four corners, and ease the bottom edge so the first layer doesn't bulge
block = extrude(Pos(0, (front + end) / 2) * RectangleRounded(width, end - front, 6), amount=s.height * 2)
stand &= chamfer(block.edges().group_by(Axis.Z)[0], 0.4)
if s.rubber:
    for x in (-width / 2 + 7.5, width / 2 - 7.5):
        for y in (front + 7.5, end - 7.5):
            stand -= Pos(x, y, 0) * extrude(Circle(s.rubber / 2 + 0.3), amount=0.8)

stand = stand.solids()[0] if len(stand.solids()) == 1 else stand
stand.label = "Zawiya prayer stand"

if __name__ == "__main__":
    box = stand.bounding_box().size
    print(f"{len(stand.solids())} solid, {box.X:.1f} x {box.Y:.1f} x {box.Z:.1f} mm, {stand.volume / 1000:.1f} cm3")
    print(f"plastic between the sticker and the phone: {SKIN:.2f} mm")
    export_step(stand, "zawiya-stand.step")
    export_stl(stand, "zawiya-stand.stl", tolerance=0.02, angular_tolerance=0.12)
    m = Mesher()
    m.add_shape(stand, linear_deflection=0.02, angular_deflection=0.12)
    m.write("zawiya-stand.3mf")
