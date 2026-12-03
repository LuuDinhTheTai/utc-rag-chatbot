"""Capture all 54 public UniPath cards with Chromium; rebuilding/seed needs no browser."""

import argparse
import json
from datetime import datetime, timezone
from pathlib import Path

from build_unipath_seed import RAW, normalize

URL = "https://unipath.vn/truong/truong-dai-hoc-giao-thong-van-tai-GHA/nganh-dao-tao"

# Keep the raw DOM observations, including missing values and the exact displayed score label.
EXTRACT = """() => Array.from(document.querySelectorAll('article.school-program-card')).map(card => {
  const text = selector => card.querySelector(selector)?.textContent.trim() || '';
  const facts = Array.from(card.querySelectorAll('.program-lookup-facts > span'));
  return {
    code: text('.program-lookup-meta span'), name: text('h3 a'),
    detail_url: card.querySelector('h3 a').href,
    metadata_text: text('.program-lookup-meta'),
    quota: facts.find(e => e.textContent.includes('Chỉ tiêu'))?.textContent.trim() || '',
    tuition: facts.find(e => e.textContent.includes('Học phí'))?.textContent.trim() || '',
    score_text: text('.school-program-score'),
    score_tooltips: Array.from(card.querySelectorAll('.school-program-score [title]')).map(e => e.title),
    admission_methods_text: text('details p'),
    combination_codes: Array.from(card.querySelectorAll('details .cutoff-block-pill')).map(e => e.textContent.trim())
  };
})"""


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=RAW)
    parser.add_argument("--headed", action="store_true", help="Show the browser while collecting public cards")
    args = parser.parse_args()
    from playwright.sync_api import sync_playwright
    with sync_playwright() as pw:
        browser = pw.chromium.launch(headless=not args.headed)
        page = browser.new_page(locale="vi-VN")
        response = page.goto(URL, wait_until="domcontentloaded", timeout=60000)
        if response is None or not response.ok:
            raise RuntimeError(f"Listing request failed: {response.status if response else 'no response'}")
        page.locator('article.school-program-card').first.wait_for(timeout=30000)
        while page.locator('button').filter(has_text="Hiện thêm").count():
            before = page.locator('article.school-program-card').count()
            page.locator('button').filter(has_text="Hiện thêm").click()
            page.wait_for_function("n => document.querySelectorAll('article.school-program-card').length > n", arg=before)
        raw = {
            "source_url": URL, "retrieved_at": datetime.now(timezone.utc).isoformat(),
            "page_title": page.title(), "card_count": page.locator('article.school-program-card').count(),
            "records": page.evaluate(EXTRACT),
        }
        browser.close()
    normalize(raw)  # Refuse partial/error pages before replacing a working dataset.
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(raw, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"Captured {raw['card_count']} programs to {args.output}")


if __name__ == "__main__":
    main()
