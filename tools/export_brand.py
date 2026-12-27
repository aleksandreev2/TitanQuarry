"""Rasterize the hand-authored site SVG for Forge or for a visual check.

Requires the Playwright Python package and its Chromium browser.
Run from the project root, e.g. python tools/export_brand.py logo
"""
from pathlib import Path
from argparse import ArgumentParser
from playwright.sync_api import sync_playwright

PAGES = Path(__file__).resolve().parents[1]
parser = ArgumentParser()
parser.add_argument("asset", choices=["logo","banner"])
parser.add_argument("--output", type=Path)
args = parser.parse_args()
logo = args.asset == "logo"
source = PAGES/"docs/media"/("titan-logo.svg" if logo else "mechanic-banner.svg")
output = args.output or (PAGES/"src/main/resources/titan-logo.png" if logo else PAGES/"build/mechanic-banner.png")
output.parent.mkdir(parents=True, exist_ok=True)
width, height = (256,256) if logo else (1680,540)
with sync_playwright() as app:
    browser=app.chromium.launch()
    page=browser.new_page(viewport={"width":width,"height":height},offline=True)
    page.goto(source.as_uri())
    assert page.locator("svg").count()==1
    page.screenshot(path=output,omit_background=True)
    browser.close()
print(output.name)
