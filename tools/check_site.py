"""Check the download, gallery and workshop against the current Forge sources."""

import json
import re
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Thread

from playwright.sync_api import sync_playwright


ROOT = Path(__file__).resolve().parents[1]


class QuietHandler(SimpleHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def copyfile(self, source, outputfile):
        try:
            super().copyfile(source, outputfile)
        except (ConnectionResetError, BrokenPipeError, ConnectionAbortedError):
            # Changing clips cancels the previous media stream mid-transfer.
            if not self.path.endswith(".mp4"):
                raise


def check(page, base):
    errors = []
    page.on("pageerror", lambda error: errors.append(str(error)))
    video = page.locator("video")
    page.goto(base + "#trailer")
    assert video.get_attribute("src") == "media/trailer.mp4", "The public link must open the trailer"
    assert page.locator("#trailer video").is_visible()
    assert video.evaluate("v => v.paused && v.currentTime === 0 && !v.muted && !v.loop")
    assert (ROOT / "docs" / video.get_attribute("poster")).is_file()
    if video.evaluate("v => v.canPlayType('video/mp4; codecs=\"avc1.64002a, mp4a.40.2\"')"):
        page.get_by_role("button", name="Play trailer").click()
        page.wait_for_function("document.querySelector('video').currentTime > 0")
        assert video.evaluate("v => !v.muted && v.duration > 38 && v.duration < 39")

    page.goto(base + "?item=side_drill#recipes")
    assert page.locator("#item").inner_text() == "Side Drill"
    assert page.locator("video").evaluate("video => video.paused")
    gradle = (ROOT / "build.gradle").read_text("utf8")
    version = re.search(r"^version = '([^']+)'", gradle, re.M)[1]
    tag = version.split("-", 1)[1]
    assert page.locator(".download").get_attribute("href").endswith(
        f"/releases/download/v{tag}/TitanQuarry-{version}.jar"
    )
    assert page.locator('#shots [data-media="side-drill.mp4"]').count() == 1
    for tab in page.locator("#shots button").all():
        media = tab.get_attribute("data-media")
        tab.click()
        assert page.locator('#shots [aria-pressed="true"]').get_attribute("data-media") == media
        if media.endswith(".mp4"):
            assert page.locator("video").get_attribute("src") == "media/" + media
            for link in page.locator(".recording a").all():
                assert link.get_attribute("href").endswith("media/" + media)
        else:
            assert page.locator(".recording").is_hidden()
        assert (ROOT / "docs/media" / media).is_file()

    page.goto(base + "?item=side_drill#trailer")
    page.locator('#shots [data-media="trailer.mp4"][aria-pressed="true"]').wait_for()
    assert video.is_visible() and video.evaluate("v => v.paused && !v.muted && !v.loop")
    assert page.locator("#item").inner_text() == "Side Drill"

    recipes = {}
    for path in (ROOT / "src/main/resources/data/titan/recipes").glob("*.json"):
        data = json.loads(path.read_text("utf8"))
        pattern = "".join(row.ljust(3) for row in data["pattern"]).ljust(9)
        recipes[path.stem] = [
            data["key"][c]["item"].split(":")[1] if c != " " else "_" for c in pattern
        ]
    assert page.evaluate("grids") == recipes
    for lang in ("en", "es", "hy", "ru"):
        page.select_option("#lang", lang)
        assert video.get_attribute("aria-label") == page.locator('#shots [aria-pressed="true"]').inner_text()
        assert str(len(recipes)) in page.locator("#all").inner_text()
        seen = []
        for group in page.locator("[data-group]").all():
            group.click()
            for item in page.locator("#items button").all():
                item.click()
                seen.append(item.get_attribute("data-item"))
                assert page.locator("#item").inner_text() == item.inner_text()
                page.locator("#recipe").evaluate("img => img.decode()")
                page.locator("#materials button").first.click()
                count = page.locator("#materials b").first.inner_text().split("×")[0]
                assert page.locator("#grid span").count() == int(count)
                assert "undefined" not in page.locator("body").inner_text()
        assert sorted(seen) == sorted(recipes), lang
    assert not errors, errors
    print(f"Verified {version}, gallery links and {len(recipes)} recipes in four languages.")


if __name__ == "__main__":
    handler = partial(QuietHandler, directory=str(ROOT / "docs"))
    with ThreadingHTTPServer(("127.0.0.1", 0), handler) as server, sync_playwright() as pw:
        Thread(target=server.serve_forever, daemon=True).start()
        try:
            browser = pw.chromium.launch()
            check(browser.new_page(reduced_motion="reduce"), f"http://127.0.0.1:{server.server_port}/")
            browser.close()
        finally:
            server.shutdown()
