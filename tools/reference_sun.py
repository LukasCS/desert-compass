"""Independent reference for the Sun's position: Skyfield with the JPL DE421 ephemeris (from the skyfield-data
package, so nothing is downloaded at run time).

Writes a CSV with, for each moment: epoch milliseconds (UTC), azimuth and true altitude of the Sun's centre in
degrees (no refraction), for one place.

Usage: python tools/reference_sun.py OUT.csv LAT LON START_YYYY-MM-DD DAYS STEP_MINUTES
"""
import csv
import datetime as dt
import sys

from skyfield.api import Loader, wgs84
from skyfield_data import get_skyfield_data_path


def sun_altaz(lat, lon, moments):
    load = Loader(get_skyfield_data_path(), expire=False)
    ts = load.timescale(builtin=True)
    eph = load("de421.bsp")
    here = eph["earth"] + wgs84.latlon(lat, lon)
    t = ts.from_datetimes(moments)
    alt, az, _ = here.at(t).observe(eph["sun"]).apparent().altaz()
    return az.degrees, alt.degrees


def main():
    out, lat, lon, start, days, step = sys.argv[1], float(sys.argv[2]), float(sys.argv[3]), sys.argv[4], int(sys.argv[5]), int(sys.argv[6])
    t0 = dt.datetime.fromisoformat(start).replace(tzinfo=dt.timezone.utc)
    moments = [t0 + dt.timedelta(minutes=step * i) for i in range(days * 24 * 60 // step)]
    az, alt = sun_altaz(lat, lon, moments)
    with open(out, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["epoch_ms", "azimuth_deg", "altitude_deg"])
        for m, a, h in zip(moments, az, alt):
            w.writerow([int(m.timestamp() * 1000), f"{a:.5f}", f"{h:.5f}"])
    print(f"wrote {out}: {len(moments)} moments")


if __name__ == "__main__":
    main()
