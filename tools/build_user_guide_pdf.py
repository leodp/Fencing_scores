"""Build the printable user guide PDF from Fencing_scores.md.

Usage (from the repository root):
    python tools/build_user_guide_pdf.py

Requires the Python packages `markdown`, `pypdf`, and `playwright`, plus
Playwright's Chromium (`python -m playwright install chromium`).
The index (table of contents) gets real page numbers by rendering twice.
"""

import html
import re
import shutil
import sys
import tempfile
from pathlib import Path

import markdown
from playwright.sync_api import sync_playwright
from pypdf import PdfReader

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "Fencing_scores.md"
OUTPUT = ROOT / "Fencing_scores_User_Guide.pdf"

CSS = """
@page {
  size: A4;
  margin: 18mm 16mm 20mm 16mm;
  @bottom-center { content: counter(page); font: 9pt 'Segoe UI', Arial, sans-serif; color: #555; }
  @bottom-right { content: "Fence! User Guide"; font: 8pt 'Segoe UI', Arial, sans-serif; color: #999; }
}
@page :first {
  @bottom-center { content: none; }
  @bottom-right { content: none; }
}
html { -webkit-print-color-adjust: exact; print-color-adjust: exact; }
body { font: 10.5pt/1.45 'Segoe UI', Arial, sans-serif; color: #1a1a1a; }
a { color: #0b5cad; text-decoration: none; }
img { max-width: 100%; }
h1, h2, h3 { color: #001582; line-height: 1.2; break-after: avoid; }
h2 { font-size: 18pt; border-bottom: 2px solid #001582; padding-bottom: 4px; margin: 22px 0 8px; }
h3 { font-size: 12.5pt; margin: 16px 0 6px; }
p, li { orphans: 3; widows: 3; }
table { border-collapse: collapse; width: 100%; margin: 8px 0 12px; font-size: 9.5pt; break-inside: auto; }
tr { break-inside: avoid; }
th, td { border: 1px solid #b8bfd6; padding: 4px 6px; text-align: left; vertical-align: top; }
th { background: #e8ecf8; }
code { font-family: Consolas, 'Courier New', monospace; font-size: 9pt; background: #f1f3f8; padding: 0 3px; border-radius: 3px; }
blockquote { margin: 10px 0; padding: 6px 12px; background: #fff7d6; border-left: 4px solid #ffd800; break-inside: avoid; }
blockquote p { margin: 0; }
figure { margin: 8px 0 12px; text-align: center; break-inside: avoid; }
figure img { width: auto; height: auto; max-width: 100%; max-height: 68mm; border: 1px solid #ccc; border-radius: 4px; }
figcaption { font-size: 8.5pt; color: #555; font-style: italic; margin-top: 3px; }
.cover { height: 250mm; display: flex; flex-direction: column; justify-content: center; align-items: center; text-align: center; break-after: page; }
.cover h1 { font-size: 30pt; margin: 0 0 20px; }
.cover img { width: 70mm; height: 70mm; border-radius: 18px; box-shadow: 0 4px 14px rgba(0,0,0,.25); }
.cover-subtitle { font-size: 14pt; color: #333; max-width: 140mm; margin-top: 24px; }
.cover-version { font-size: 11pt; color: #666; margin-top: 12px; }
.toc { break-after: page; }
.toc h2 { margin-top: 0; }
.toc ol { list-style: none; padding: 0; margin: 0; }
.toc li { margin: 0; }
.toc .entry { display: flex; align-items: baseline; color: #1a1a1a; }
.toc .entry .title { flex: 0 0 auto; }
.toc .entry .dots { flex: 1 1 auto; border-bottom: 1px dotted #999; margin: 0 6px; transform: translateY(-3px); }
.toc .entry .page { flex: 0 0 auto; min-width: 18px; text-align: right; }
.toc .level2 { font-weight: 600; margin-top: 7px; font-size: 11pt; }
.toc .level3 { padding-left: 18px; font-size: 9.8pt; margin-top: 1px; }
table.icons { width: auto; margin: 10px auto; }
table.icons td { border: none; text-align: center; padding: 6px 18px; }
table.icons img { border-radius: 12px; }
"""


def split_source(text):
    start = text.index("<!-- TOC -->")
    end = text.index("<!-- /TOC -->") + len("<!-- /TOC -->")
    return text[:start], text[end:]


def wrap_figures(body):
    pattern = re.compile(r'<p><img alt="([^"]*)" src="([^"]+)"\s*/?>\s*(?:</p>\s*<p>)?<em>(.*?)</em></p>', re.S)
    return pattern.sub(r'<figure><img alt="\1" src="\2"><figcaption>\3</figcaption></figure>', body)


def heading_entries(body):
    entries = []
    for level, ident, inner in re.findall(r'<h([23]) id="([^"]+)">(.*?)</h\1>', body, re.S):
        title = html.unescape(re.sub(r"<[^>]+>", "", inner)).strip()
        entries.append((int(level), ident, title))
    return entries


def toc_html(entries, pages):
    items = []
    for level, ident, title in entries:
        page = pages.get(ident, "")
        items.append(
            f'<li class="level{level}"><a class="entry" href="#{ident}">'
            f'<span class="title">{html.escape(title)}</span><span class="dots"></span>'
            f'<span class="page">{page}</span></a></li>'
        )
    return '<section class="toc"><h2 id="contents">Contents</h2><ol>' + "".join(items) + "</ol></section>"


def build_html(cover_md, body_html, entries, pages):
    cover = markdown.markdown(cover_md, extensions=["extra"])
    return (
        f'<!DOCTYPE html><html><head><meta charset="utf-8"><base href="{ROOT.as_uri()}/">'
        f"<title>Fence! User Guide</title><style>{CSS}</style></head><body>"
        f'<section class="cover">{cover}</section>{toc_html(entries, pages)}{body_html}</body></html>'
    )


def render_pdf(page, html_text, pdf_path, work_dir):
    html_path = work_dir / "guide.html"
    html_path.write_text(html_text, encoding="utf-8")
    page.goto(html_path.as_uri(), wait_until="networkidle")
    page.pdf(path=str(pdf_path), prefer_css_page_size=True, print_background=True)


def normalize(text):
    return re.sub(r"\s+", " ", text).strip().lower()


def locate_headings(pdf_path, entries):
    pages = [normalize(page.extract_text() or "") for page in PdfReader(str(pdf_path)).pages]
    last_title = normalize(entries[-1][2])
    toc_end = next(i for i, text in enumerate(pages) if last_title in text)
    found = {}
    for _, ident, title in entries:
        needle = normalize(title)
        for index in range(toc_end + 1, len(pages)):
            if needle in pages[index]:
                found[ident] = index + 1
                break
        else:
            sys.exit(f"Heading not found in PDF: {title}")
    return found


def main():
    source = SOURCE.read_text(encoding="utf-8")
    cover_md, body_md = split_source(source)
    body_html = wrap_figures(markdown.markdown(body_md, extensions=["extra", "toc", "sane_lists"]))
    figures = body_html.count("<figure>")
    images = len(re.findall(r'!\[[^\]]*\]\(', body_md))
    if figures != images:
        sys.exit(f"Only {figures} of {images} images were converted to figures; check the caption format.")
    entries = heading_entries(body_html)

    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as temp, sync_playwright() as playwright:
        work_dir = Path(temp)
        pdf_path = work_dir / "guide.pdf"
        browser = playwright.chromium.launch()
        page = browser.new_page()
        pages = {ident: "00" for _, ident, _ in entries}
        for _ in range(3):
            render_pdf(page, build_html(cover_md, body_html, entries, pages), pdf_path, work_dir)
            located = locate_headings(pdf_path, entries)
            if located == pages:
                break
            pages = located
        else:
            render_pdf(page, build_html(cover_md, body_html, entries, pages), pdf_path, work_dir)
        browser.close()
        shutil.copyfile(pdf_path, OUTPUT)

    print(f"Wrote {OUTPUT.relative_to(ROOT)} ({len(PdfReader(str(OUTPUT)).pages)} pages, {len(entries)} index entries)")


if __name__ == "__main__":
    main()
