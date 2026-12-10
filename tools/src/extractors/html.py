"""HTML content extractor.

Single-pass extraction returning text, title, and metadata together so callers
never parse the same HTML document twice.

Note: OCR is out of scope for this release. Optional ``ocr_extractor`` hooks are
preserved for compatibility when explicitly supplied, but disabled by default.
"""

import logging
import re
from typing import Any, Dict, List, Optional
from urllib.parse import urljoin

from bs4 import BeautifulSoup, Comment, NavigableString, Tag

from ..exceptions import ParsingError

logger = logging.getLogger(__name__)

_META_CHARSET_RE = re.compile(
    rb'<meta[^>]+charset=["\']?\s*([a-zA-Z0-9_\-]+)',
    re.IGNORECASE,
)


def _decode_html_bytes(html_bytes: bytes) -> str:
    """Decode raw HTML bytes honoring BOM, <meta charset>, UTF-8, and fallbacks."""
    # Check UTF-8 BOM
    if html_bytes.startswith(b"\xef\xbb\xbf"):
        return html_bytes.decode("utf-8-sig", errors="replace")

    # Try strict UTF-8 first (covers the vast majority of modern Vietnamese/English pages)
    try:
        return html_bytes.decode("utf-8")
    except UnicodeDecodeError:
        pass

    # Look for declared charset in first 4 KB
    match = _META_CHARSET_RE.search(html_bytes[:4096])
    if match:
        declared = match.group(1).decode("ascii", errors="ignore").strip()
        if declared:
            try:
                return html_bytes.decode(declared, errors="replace")
            except LookupError:
                pass

    # Fallback for legacy Vietnamese / Western pages
    for enc in ("cp1258", "cp1252", "latin-1"):
        try:
            return html_bytes.decode(enc)
        except UnicodeDecodeError:
            continue
    return html_bytes.decode("latin-1", errors="replace")


class HTMLExtractor:
    """Extract clean structured text and metadata from HTML documents in a single pass."""

    REMOVE_TAGS = {"script", "style", "noscript", "iframe", "object", "embed", "svg", "canvas", "template"}
    BOILERPLATE_TAGS = {"nav", "header", "footer", "aside", "form"}
    BOILERPLATE_ATTR_RE = re.compile(
        r"(^|[\s_-])(sidebar|breadcrumb|navbar|main-menu|nav-menu|footer|site-header|pager|pagination|social|share|banner|popup|cookie)($|[\s_-])",
        re.IGNORECASE,
    )
    MAIN_CONTENT_SELECTORS = (
        "main",
        "article",
        ".region-content",
        ".node-content",
        ".field-name-body",
        "#main-content",
        "#content",
        ".article-content",
        ".post-content",
    )
    HEADING_TAGS = {"h1": 1, "h2": 2, "h3": 3, "h4": 4, "h5": 5, "h6": 6}
    BLOCK_TAGS = {"h1", "h2", "h3", "h4", "h5", "h6", "p", "table", "ul", "ol", "li", "blockquote", "pre", "dl", "dt", "dd", "div", "section", "article", "main"}

    def __init__(self, ocr_extractor=None, http_client=None):
        self.ocr_extractor = ocr_extractor
        self.http_client = http_client

    def _is_boilerplate_element(self, tag: Tag) -> bool:
        if tag.name in self.BOILERPLATE_TAGS:
            return True
        if tag.name in ("body", "html", "main", "article"):
            return False
        role = (tag.get("role") or "").strip().lower()
        if role in ("navigation", "banner", "contentinfo", "complementary", "search"):
            return True
        attrs = " ".join(
            [str(tag.get("id") or "")]
            + [str(c) for c in (tag.get("class") or [])]
        ).strip()
        if attrs and self.BOILERPLATE_ATTR_RE.search(attrs):
            return True
        return False

    def _select_content_root(self, soup: BeautifulSoup) -> Tag:
        body = soup.body if soup.body else soup
        for selector in self.MAIN_CONTENT_SELECTORS:
            candidate = soup.select_one(selector)
            if candidate is not None:
                candidate_text = " ".join(candidate.get_text(" ", strip=True).split())
                if len(candidate_text) >= 80:
                    return candidate
        return body

    def _extract_table_block(self, table: Tag) -> str:
        rows_out: List[str] = []
        has_header = bool(table.find("th"))
        max_cols = 0
        for tr in table.find_all("tr"):
            # Skip rows belonging to nested tables (handled when encountered or flattened)
            if tr.find_parent("table") is not table:
                continue
            cells: List[str] = []
            for cell in tr.find_all(["th", "td"], recursive=False):
                cell_text = " ".join(cell.get_text(" ", strip=True).split())
                if cell_text:
                    cells.append(cell_text)
            if cells:
                max_cols = max(max_cols, len(cells))
                rows_out.append(" | ".join(cells))
        if not rows_out:
            return ""
        # Single-column layout table without headers -> treat as paragraphs
        if max_cols <= 1 and not has_header:
            return "\n\n".join(rows_out)
        return "\n".join(rows_out)

    def _collect_blocks(self, root: Tag) -> List[str]:
        blocks: List[str] = []

        def walk(node: Tag) -> None:
            for child in node.children:
                if isinstance(child, NavigableString):
                    txt = " ".join(str(child).split())
                    if txt:
                        blocks.append(txt)
                    continue
                if not isinstance(child, Tag):
                    continue
                if self._is_boilerplate_element(child):
                    continue
                name = (child.name or "").lower()
                if name in self.HEADING_TAGS:
                    heading_text = " ".join(child.get_text(" ", strip=True).split())
                    if heading_text:
                        blocks.append(f"{'#' * self.HEADING_TAGS[name]} {heading_text}")
                    continue
                if name == "table":
                    table_text = self._extract_table_block(child)
                    if table_text:
                        blocks.append(table_text)
                    continue
                if name in ("ul", "ol"):
                    items: List[str] = []
                    for li in child.find_all("li", recursive=False):
                        li_text = " ".join(li.get_text(" ", strip=True).split())
                        if li_text:
                            items.append(f"- {li_text}")
                    if items:
                        blocks.append("\n".join(items))
                    continue
                if name in ("p", "blockquote", "pre", "dt", "dd"):
                    text = " ".join(child.get_text(" ", strip=True).split())
                    if text:
                        blocks.append(text)
                    continue
                if name in self.BLOCK_TAGS:
                    has_nested_block = any(
                        isinstance(desc, Tag) and (desc.name or "").lower() in self.BLOCK_TAGS
                        for desc in child.children
                    )
                    if has_nested_block:
                        walk(child)
                    else:
                        text = " ".join(child.get_text(" ", strip=True).split())
                        if text:
                            blocks.append(text)
                    continue
                # Inline container (span, a, strong, etc.) at root level
                text = " ".join(child.get_text(" ", strip=True).split())
                if text:
                    blocks.append(text)

        walk(root)
        return blocks

    def extract(self, html_bytes: bytes, url: str) -> Dict[str, Any]:
        """Extract text, title, and metadata from HTML bytes.

        Returns:
            Dict with keys: ``text``, ``title``, ``metadata``, ``ocr_text``, ``image_count``.
        """
        if not html_bytes:
            return {
                "text": "",
                "title": "Untitled",
                "metadata": {},
                "ocr_text": "",
                "image_count": 0,
            }

        try:
            html = _decode_html_bytes(html_bytes)
            soup = BeautifulSoup(html, "html.parser")

            # Extract metadata before decomposing tags
            metadata = self._extract_metadata(soup)

            # Extract title handling nested elements (soup.title.string is None when nested)
            title = ""
            if soup.title:
                title = " ".join(soup.title.get_text(" ", strip=True).split())
            if not title and metadata.get("og_title"):
                title = metadata["og_title"]
            if not title:
                h1 = soup.find("h1")
                if h1:
                    title = " ".join(h1.get_text(" ", strip=True).split())

            # Remove noise tags
            for tag in soup(self.REMOVE_TAGS):
                tag.decompose()

            # Remove HTML comments
            for comment in soup.find_all(string=lambda text: isinstance(text, Comment)):
                comment.extract()

            # Optional OCR hook (disabled unless explicitly provided)
            ocr_text = ""
            image_count = 0
            if self.ocr_extractor and self.http_client:
                ocr_text, image_count = self._extract_text_from_images(soup, url)

            root = self._select_content_root(soup)
            blocks = self._collect_blocks(root)
            text = self._normalize_whitespace("\n\n".join(blocks))

            # Fallback if boilerplate filtering removed all content on minimalist pages
            if not text:
                body = soup.body if soup.body else soup
                text = self._normalize_whitespace(body.get_text(separator="\n", strip=True))

            if ocr_text:
                text = (text + "\n\n" + ocr_text).strip()

            metadata["ocr_enabled"] = self.ocr_extractor is not None
            metadata["images_processed"] = image_count

            logger.debug(
                "Extracted %d chars from HTML: %s (title: %s)",
                len(text), url, title or "Untitled",
            )

            return {
                "text": text,
                "title": title or "Untitled",
                "metadata": metadata,
                "ocr_text": ocr_text,
                "image_count": image_count,
            }

        except Exception as e:
            raise ParsingError(f"Failed to parse HTML from {url}: {e}") from e

    def _normalize_whitespace(self, text: str) -> str:
        text = text.replace("\t", " ")
        text = re.sub(r" +", " ", text)
        text = re.sub(r"\n\s*\n\s*\n+", "\n\n", text)
        lines = [line.strip() for line in text.split("\n")]
        return "\n".join(lines).strip()

    def _extract_metadata(self, soup: BeautifulSoup) -> Dict[str, Any]:
        metadata: Dict[str, Any] = {}

        meta_desc = soup.find("meta", attrs={"name": re.compile(r"^description$", re.I)})
        if meta_desc and meta_desc.get("content"):
            metadata["description"] = meta_desc["content"].strip()

        meta_keywords = soup.find("meta", attrs={"name": re.compile(r"^keywords$", re.I)})
        if meta_keywords and meta_keywords.get("content"):
            metadata["keywords"] = meta_keywords["content"].strip()

        meta_author = soup.find("meta", attrs={"name": re.compile(r"^author$", re.I)})
        if meta_author and meta_author.get("content"):
            metadata["author"] = meta_author["content"].strip()

        og_title = soup.find("meta", attrs={"property": "og:title"})
        if og_title and og_title.get("content"):
            metadata["og_title"] = og_title["content"].strip()

        return metadata

    def _extract_text_from_images(self, soup: BeautifulSoup, base_url: str) -> tuple[str, int]:
        """Optional OCR helper (only invoked if ``ocr_extractor`` is explicitly configured)."""
        if not self.ocr_extractor or not self.http_client:
            return "", 0

        img_tags = soup.find_all("img")
        if not img_tags:
            return "", 0

        ocr_texts = []
        successful_count = 0

        for idx, img in enumerate(img_tags):
            try:
                img_src = img.get("src")
                if not img_src:
                    continue
                img_url = urljoin(base_url, img_src)
                if img_url.startswith("data:"):
                    continue
                result = self.ocr_extractor.extract_from_url(img_url, self.http_client, min_confidence=0.3)
                if result.text and len(result.text) > 20:
                    ocr_texts.append(f"[Image: {img_url}]\n{result.text}")
                    successful_count += 1
            except Exception as e:
                logger.warning("Failed to OCR image %d on %s: %s", idx + 1, base_url, e)
                continue

        return "\n\n".join(ocr_texts), successful_count
