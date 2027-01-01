"""Writes a made-up drive for the replay app, in the format of a recording: time, kind, data. Nothing in it comes from a real car."""
import math, sys

MI = 1.609344
rows = []
def put(t, kind, data): rows.append((t, kind, data))
def frame(t, *b): put(t, 'FRAME', ' '.join('%02X' % x for x in b))
def doors(t, open_=0, low=0): frame(t, 0x24, 2, 0x01 | open_, 0x02 | low)

def speed(t):                                                   # mph: parked, town, a stop, highway, parked
    points = [(0, 0), (12, 0), (24, 28), (45, 31), (56, 0), (64, 0), (88, 62), (135, 65), (160, 24), (174, 0), (190, 0)]
    for (a, x), (b, y) in zip(points, points[1:]):
        if t <= b: return x + (y - x) * (1 - math.cos(math.pi * (t - a) / (b - a))) / 2
    return 0

frame(0.1, 0x21, 9, 0x90, 0x23, 0x48, 0x48, 0x01, 0, 0, 0, 0)   # climate on, fan 3, 72 and 72 F
doors(0.5); doors(2, 0x40); doors(6)                            # the driver's door opens and closes
doors(9, 0, 0x04)                                               # lights
frame(70, 0x21, 9, 0xD0, 0x35, 0x46, 0x46, 0x01, 0, 0, 0, 0)    # A/C, fan 5, 70 F

miles, needle = 0.0, 40.0                                       # the economy gauge: 40 hardly uses fuel
for i in range(0, 1900):
    t = i / 10; v = speed(t); a = speed(t + .5) - speed(t - .5)
    miles += v / 36000
    goal = 40 if v < 1 or a < -.3 else 12 if a > 1.5 else 22 if v > 50 else 34
    needle += max(-1, min(1, goal - needle))
    gauge = (round(needle) + 1) & 31                            # 1 to 41, cut to 5 bits like the real box does
    trip, reach = round(miles * 10), 540 - int(miles)
    frame(t, 0x33, 15, 1, gauge, 0x01, 0xC2, 0xFF, 0xFF, 0, 0, trip >> 16, trip >> 8 & 255, trip & 255, reach >> 8, reach & 255, 0xC0, 0x1A)
    if i % 10 == 0: put(t + .05, 'SPEED', '%.1f' % (v * MI))    # GPS, once a second, km/h
doors(182, 0x40, 0x04); doors(186, 0, 0x04)                     # arrived: the door opens

rows.sort(key=lambda r: r[0])
with open(sys.argv[1] if len(sys.argv) > 1 else 'drive.txt', 'w') as f:
    for t, kind, data in rows: f.write('%02d:%02d:%06.3f %s %s\n' % (t // 3600, t // 60 % 60, t % 60, kind, data))
