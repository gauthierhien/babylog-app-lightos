#!/usr/bin/env python3
"""Writes 14 days of made-up entries ending now, for screenshots and manual tests.

Usage: python3 seed_demo.py OUT_DIR [--days 14] [--tz Europe/Paris]
Then copy OUT_DIR/events-*.json into files/shared/babylog/ of the tool, e.g. on the emulator:
  adb push OUT_DIR/. /data/local/tmp/babylog-seed/
  adb shell run-as com.gauthierhien.babylog sh -c 'mkdir -p files/shared/babylog && cp /data/local/tmp/babylog-seed/*.json files/shared/babylog/'
"""
import argparse, json, random, uuid, os
from datetime import datetime, timedelta
from zoneinfo import ZoneInfo

p = argparse.ArgumentParser()
p.add_argument("out")
p.add_argument("--days", type=int, default=14)
p.add_argument("--tz", default="Europe/Paris")
a = p.parse_args()
tz = ZoneInfo(a.tz)
rnd = random.Random(7)
now = datetime.now(tz).replace(second=0, microsecond=0)
events = []

def iso(t): return t.isoformat(timespec="seconds")
def add(kind, start, end=None, **details):
    if start > now: return
    if end is not None and end > now: end = None if kind in ("nap", "night_waking", "breastfeeding") else end
    e = {"id": str(uuid.uuid4()), "type": kind, "start": iso(start)}
    if end is not None: e["end"] = iso(end)
    if details: e["details"] = details
    e["updatedAt"] = iso(end or start)
    events.append(e)

def at(day, h, m=0): return datetime(day.year, day.month, day.day, h, m, tzinfo=tz)
def jitter(t, minutes): return t + timedelta(minutes=rnd.randint(-minutes, minutes))

today = now.date()
for i in range(a.days - 1, -1, -1):
    d = today - timedelta(days=i)
    add("wake", jitter(at(d, 7, 0), 25), mood=rnd.choice(["good", "good", "neutral"]), how="natural")
    for (h, m, length) in [(9, 30, 60), (13, 15, 100), (16, 45, 35)]:
        s = jitter(at(d, h, m), 20)
        add("nap", s, s + timedelta(minutes=length + rnd.randint(-20, 20)), place=rnd.choice(["bed", "bed", "stroller", "carrier"]))
    for h in (7, 10, 14, 18):
        s = jitter(at(d, h, 30), 20)
        if rnd.random() < 0.5:
            add("bottle", s, ml=rnd.choice([120, 150, 150, 180]), milk="formula")
        else:
            l = rnd.randint(6, 12); r = rnd.randint(4, 10)
            mid = s + timedelta(minutes=l); e = mid + timedelta(minutes=r)
            add("breastfeeding", s, e, segments=[{"side": "left", "start": iso(s), "end": iso(mid)}, {"side": "right", "start": iso(mid), "end": iso(e)}])
    add("solids", jitter(at(d, 12, 0), 15), food=rnd.choice(["Carrot", "Apple", "Pear", "Sweet potato"]), amount=rnd.choice(["little", "some"]))
    for h in range(7, 20, 2):
        if rnd.random() < 0.85:
            add("diaper", jitter(at(d, h, 15), 20), content=rnd.choice(["wet", "wet", "wet", "dirty", "mixed"]))
    bed = jitter(at(d, 19, 40), 20)
    add("bedtime", bed, mood="good")
    if rnd.random() < 0.7:
        w = jitter(at(d + timedelta(days=1), 2, 30), 60)
        add("night_waking", w, w + timedelta(minutes=rnd.randint(10, 35)))
    if i % 7 == 0:
        add("weight", at(d, 9, 0), grams=5000 + (a.days - i) * 28 + rnd.randint(-40, 40))
    if i in (5, 4):
        add("temperature", at(d, 18, 10), celsius=round(37.6 + rnd.random(), 1))
        add("medication", at(d, 18, 20), name="Paracetamol", dose="2.5 ml")

events.sort(key=lambda e: e["start"])
months = {}
for e in events:
    months.setdefault(e["start"][:7], []).append(e)
os.makedirs(a.out, exist_ok=True)
for m, items in months.items():
    with open(os.path.join(a.out, f"events-{m}.json"), "w") as f:
        json.dump({"version": 1, "events": items}, f, indent=2)
print(f"{len(events)} entries in {len(months)} month files written to {a.out}")
