"""Structure-aware text chunker for RAG ingestion.

Properties:
- Validates ``min_chunk_size <= target_chunk_size <= max_chunk_size`` and
  ``0 <= overlap_size < target_chunk_size``.
- Preserves sentence-ending punctuation (Vietnamese, English, CJK).
- Enforces ``max_chunk_size`` as a true hard upper bound (characters, sized to
  stay well within ``embeddinggemma``'s context window).
- Supports configurable character overlap between adjacent chunks.
- Preserves heading context (markdown ``# ...`` or ``[Page N]`` markers) and
  keeps small table blocks intact when they fit within ``max_chunk_size``.
- Never emits empty chunks; ``char_count`` always equals ``len(body)``.
"""

import logging
import re
from typing import Any, Dict, List, Optional

from .exceptions import ContentTooLargeError

logger = logging.getLogger(__name__)

# Split AFTER sentence-ending punctuation followed by whitespace (keeps punctuation!)
_SENTENCE_SPLIT_RE = re.compile(r"(?<=[.!?。！？])\s+")
_HEADING_LINE_RE = re.compile(r"^(#{1,6}\s+.+|\[Page\s+\d+\])$")
_PAGE_MARKER_RE = re.compile(r"^\[Page\s+(\d+)\]$")
_MD_HEADING_RE = re.compile(r"^#{1,6}\s+(.+)$")
_MAX_LOCATOR_CHARS = 240


class Chunker:
    """Chunk text into bounded, context-preserving segments for embedding."""

    def __init__(
        self,
        target_chunk_size: int = 512,
        min_chunk_size: int = 100,
        max_chunk_size: int = 1024,
        overlap_size: int = 80,
        max_input_chars: int = 5_000_000,
    ):
        if min_chunk_size <= 0:
            raise ValueError("min_chunk_size must be > 0")
        if target_chunk_size < min_chunk_size:
            raise ValueError("target_chunk_size must be >= min_chunk_size")
        if max_chunk_size < target_chunk_size:
            raise ValueError("max_chunk_size must be >= target_chunk_size")
        if overlap_size < 0 or overlap_size >= target_chunk_size:
            raise ValueError("overlap_size must satisfy 0 <= overlap_size < target_chunk_size")
        if max_input_chars <= 0:
            raise ValueError("max_input_chars must be > 0")

        self.target_chunk_size = target_chunk_size
        self.min_chunk_size = min_chunk_size
        self.max_chunk_size = max_chunk_size
        self.overlap_size = overlap_size
        self.max_input_chars = max_input_chars

    @staticmethod
    def _format_locator(page_label: Optional[str], section_label: Optional[str]) -> Optional[str]:
        parts: List[str] = []
        if page_label:
            parts.append(page_label)
        if section_label:
            parts.append(f"Mục: {section_label}" if not page_label else section_label)
        if not parts:
            return None
        combined = " · ".join(parts).strip()
        if len(combined) > _MAX_LOCATOR_CHARS:
            return combined[: _MAX_LOCATOR_CHARS - 1].rstrip() + "…"
        return combined

    def chunk_text(self, text: str) -> List[Dict[str, Any]]:
        """Split ``text`` into ordered chunk dicts (``position``, ``body``, ``char_count``, ``locator``)."""
        if not text or not text.strip():
            return []

        if len(text) > self.max_input_chars:
            raise ContentTooLargeError(
                f"Input text ({len(text)} chars) exceeds max_input_chars ({self.max_input_chars})"
            )

        blocks = self._split_into_blocks(text)
        raw_chunks: List[tuple[str, Optional[str]]] = []
        current_heading: Optional[str] = None
        current_page: Optional[str] = None
        current_section: Optional[str] = None
        current_locator: Optional[str] = None
        current_parts: List[str] = []
        current_len = 0

        def flush() -> None:
            nonlocal current_parts, current_len, current_locator
            if not current_parts:
                return
            body = "\n".join(current_parts).strip()
            if body:
                raw_chunks.append((body, current_locator))
            current_parts = []
            current_len = 0
            current_locator = self._format_locator(current_page, current_section)

        def start_with_context(table_header: Optional[str] = None) -> None:
            nonlocal current_parts, current_len, current_locator
            current_locator = self._format_locator(current_page, current_section)
            prefix_parts: List[str] = []
            if current_heading:
                prefix_parts.append(current_heading)
            if table_header:
                prefix_parts.append(table_header)
            elif self.overlap_size > 0 and raw_chunks:
                tail = self._extract_overlap(raw_chunks[-1][0], self.overlap_size)
                if tail and (not current_heading or tail != current_heading):
                    prefix_parts.append(tail)
            prefix = "\n".join(prefix_parts).strip()
            # Only prepend context if it leaves meaningful room for new content
            if prefix and len(prefix) <= self.max_chunk_size // 2:
                current_parts = [prefix]
                current_len = len(prefix)

        for block_type, content in blocks:
            if block_type == "heading":
                # Flush previous section if it meets minimum size
                if current_parts and current_len >= self.min_chunk_size:
                    flush()
                page_match = _PAGE_MARKER_RE.match(content)
                if page_match:
                    current_page = f"Trang {page_match.group(1)}"
                else:
                    md_match = _MD_HEADING_RE.match(content)
                    if md_match:
                        current_section = md_match.group(1).strip()
                current_heading = content
                next_locator = self._format_locator(current_page, current_section)
                if not current_parts:
                    current_parts = [content]
                    current_len = len(content)
                    current_locator = next_locator
                elif current_len + 1 + len(content) <= self.max_chunk_size:
                    current_parts.append(content)
                    current_len += 1 + len(content)
                    if current_locator is None or all(_HEADING_LINE_RE.match(p) for p in current_parts):
                        current_locator = next_locator
                else:
                    flush()
                    current_parts = [content]
                    current_len = len(content)
                    current_locator = next_locator
                continue

            table_header: Optional[str] = None
            if block_type == "table":
                # Keep whole table intact if it fits within max_chunk_size
                if len(content) <= self.max_chunk_size:
                    if current_parts and current_len + 1 + len(content) > self.max_chunk_size:
                        flush()
                        if current_heading and len(current_heading) + 1 + len(content) <= self.max_chunk_size:
                            current_parts = [current_heading]
                            current_len = len(current_heading)
                            current_locator = self._format_locator(current_page, current_section)
                    if not current_parts:
                        current_locator = self._format_locator(current_page, current_section)
                    current_parts.append(content)
                    current_len += (1 if len(current_parts) > 1 else 0) + len(content)
                    if current_len >= self.target_chunk_size:
                        flush()
                    continue
                # Oversized table: split row-by-row preserving header row on continuation chunks
                table_rows = [line for line in content.splitlines() if line.strip()]
                if len(table_rows) >= 2 and len(table_rows[0]) <= self.max_chunk_size // 2:
                    table_header = table_rows[0]
                    if current_parts and current_len >= self.min_chunk_size:
                        flush()
                    if not current_parts:
                        start_with_context(table_header=table_header)
                    else:
                        if current_len + 1 + len(table_header) <= self.max_chunk_size:
                            current_parts.append(table_header)
                            current_len += 1 + len(table_header)
                        else:
                            flush()
                            start_with_context(table_header=table_header)
                    units = table_rows[1:]
                else:
                    units = table_rows
            else:
                units = self._split_sentences(content)

            active_locator = self._format_locator(current_page, current_section)
            for unit in units:
                if len(unit) > self.max_chunk_size:
                    flush()
                    for piece in self._split_long_unit(unit):
                        if current_heading and len(current_heading) + 1 + len(piece) <= self.max_chunk_size:
                            raw_chunks.append((f"{current_heading}\n{piece}", active_locator))
                        else:
                            raw_chunks.append((piece, active_locator))
                    continue

                sep = 1 if current_parts else 0
                would_exceed_max = current_parts and (current_len + sep + len(unit) > self.max_chunk_size)
                would_exceed_target = (
                    current_parts
                    and current_len >= self.min_chunk_size
                    and (current_len + sep + len(unit) > self.target_chunk_size)
                )

                if would_exceed_max or would_exceed_target:
                    flush()
                    start_with_context(table_header=table_header)
                    # Ensure context + unit still obeys hard max_chunk_size
                    if current_parts and (current_len + 1 + len(unit) > self.max_chunk_size):
                        if table_header and len(table_header) + 1 + len(unit) <= self.max_chunk_size:
                            current_parts = [table_header]
                            current_len = len(table_header)
                        else:
                            current_parts = []
                            current_len = 0

                if current_parts:
                    current_parts.append(unit)
                    current_len += 1 + len(unit)
                else:
                    current_parts = [unit]
                    current_len = len(unit)
                    current_locator = active_locator

        flush()

        chunk_objects: List[Dict[str, Any]] = []
        for body, locator in raw_chunks:
            cleaned = body.strip()
            if not cleaned:
                continue
            # Final safety guarantee: never exceed max_chunk_size
            if len(cleaned) > self.max_chunk_size:
                for sub in self._split_long_unit(cleaned):
                    s = sub.strip()
                    if s:
                        chunk_objects.append({
                            "position": len(chunk_objects),
                            "body": s,
                            "char_count": len(s),
                            "locator": locator,
                        })
            else:
                chunk_objects.append({
                    "position": len(chunk_objects),
                    "body": cleaned,
                    "char_count": len(cleaned),
                    "locator": locator,
                })

        if chunk_objects:
            logger.debug(
                "Chunked %d chars into %d chunk(s) (avg %d chars/chunk)",
                len(text), len(chunk_objects), len(text) // len(chunk_objects),
            )
        return chunk_objects

    def _split_into_blocks(self, text: str) -> List[tuple[str, str]]:
        """Classify paragraphs into ('heading' | 'table' | 'paragraph', content)."""
        blocks: List[tuple[str, str]] = []
        raw_paragraphs = re.split(r"\n\s*\n+", text.strip())

        for para in raw_paragraphs:
            lines = [ln.strip() for ln in para.splitlines() if ln.strip()]
            if not lines:
                continue

            idx = 0
            while idx < len(lines):
                line = lines[idx]
                if _HEADING_LINE_RE.match(line):
                    blocks.append(("heading", line))
                    idx += 1
                elif " | " in line:
                    table_lines = []
                    while idx < len(lines) and " | " in lines[idx]:
                        table_lines.append(lines[idx])
                        idx += 1
                    blocks.append(("table", "\n".join(table_lines)))
                else:
                    para_lines = []
                    while idx < len(lines) and not _HEADING_LINE_RE.match(lines[idx]) and " | " not in lines[idx]:
                        para_lines.append(lines[idx])
                        idx += 1
                    blocks.append(("paragraph", " ".join(para_lines)))

        return blocks

    def _split_sentences(self, text: str) -> List[str]:
        parts = _SENTENCE_SPLIT_RE.split(text.strip())
        return [s.strip() for s in parts if s.strip()]

    def _split_long_unit(self, unit: str) -> List[str]:
        """Split a unit exceeding ``max_chunk_size`` at word boundaries, or hard-split long words."""
        words = unit.split()
        chunks: List[str] = []
        current: List[str] = []
        current_len = 0

        for word in words:
            if len(word) > self.max_chunk_size:
                if current:
                    chunks.append(" ".join(current))
                    current = []
                    current_len = 0
                for i in range(0, len(word), self.max_chunk_size):
                    chunks.append(word[i : i + self.max_chunk_size])
                continue

            sep = 1 if current else 0
            if current and current_len + sep + len(word) > self.max_chunk_size:
                chunks.append(" ".join(current))
                current = [word]
                current_len = len(word)
            else:
                current.append(word)
                current_len += sep + len(word)

        if current:
            chunks.append(" ".join(current))
        return chunks

    @staticmethod
    def _extract_overlap(previous_chunk: str, overlap_size: int) -> str:
        """Take up to ``overlap_size`` trailing characters aligned to a word boundary."""
        if len(previous_chunk) <= overlap_size:
            return previous_chunk
        tail = previous_chunk[-overlap_size:]
        space_idx = tail.find(" ")
        if 0 < space_idx < len(tail) - 1:
            return tail[space_idx + 1 :].strip()
        return tail.strip()
