"""Check the declared size map against Android's documented/AOSP host selection."""

from math import ceil
from pathlib import Path
import re
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
src = (
    root / "app/src/main/java/dev/timekind/clock/widget/ClockWidget.kt"
).read_text()
res = root / "app/src/main/res"
layout = ET.parse(res / "layout/widget_clock.xml").getroot()
info = ET.parse(res / "xml/widget_clock_info.xml").getroot()
android = "{http://schemas.android.com/apk/res/android}"

width, height = map(
    int, re.findall(r"private const val WIDE_(?:WIDTH|HEIGHT)_DP = (\d+)", src)
)
assert "SizeF(0f, 0f) to compact" in src
assert "SizeF(WIDE_WIDTH_DP.toFloat(), WIDE_HEIGHT_DP.toFloat()) to wide" in src
assert "if (homeZone == null)" in src and "manager.updateAppWidget(ids, compact)" in src
assert "OPTION_APPWIDGET_MIN_WIDTH) >= WIDE_WIDTH_DP" in src
assert "OPTION_APPWIDGET_MIN_HEIGHT) >= WIDE_HEIGHT_DP" in src


def select(host_size, has_home=True):
    # Match AOSP RemoteViews.findBestFitLayout: fit first, then nearest; minimum if no size.
    choices = {(0, 0): "compact"}
    if has_home:
        choices[width, height] = "wide"
    if host_size is None:
        return choices[0, 0]
    w, h = host_size
    fitting = [size for size in choices if ceil(w) >= size[0] and ceil(h) >= size[1]]
    closest = min(fitting, key=lambda size: (w - size[0]) ** 2 + (h - size[1]) ** 2)
    return choices[closest]


assert select(None) == "compact"
assert select((112, 64)) == "compact"
assert select((width - 1, height)) == "compact"
assert select((width, height - 1)) == "compact"
assert select((width, height)) == "wide"
assert select((320, 100)) == "wide"
assert select((320, 100), has_home=False) == "compact"

assert info.attrib[android + "updatePeriodMillis"] == "0"
assert int(info.attrib[android + "maxResizeWidth"].removesuffix("dp")) >= width
clocks = list(layout.iter("TextClock"))
assert len(clocks) == 2 and all(
    android + "timeZone" not in clock.attrib for clock in clocks
)
home = next(
    view
    for view in layout.iter()
    if view.get(android + "id") == "@+id/widget_home_panel"
)
assert home.attrib[android + "visibility"] == "gone"
# RemoteViews may recycle the same view on resize or after clearing Home.
assert "setViewVisibility(R.id.widget_home_panel, if (homeZone == null) View.GONE else View.VISIBLE)" in src
print("Widget responsive layout contract passed.")
