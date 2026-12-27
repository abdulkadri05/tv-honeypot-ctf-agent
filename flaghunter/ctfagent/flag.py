from __future__ import annotations
import re
from typing import List

class FlagFinder:

    def __init__(self, patterns: List[str]):
        self._res = [re.compile(p) for p in patterns]

    def find(self, text: str) -> List[str]:
        if not text:
            return []
        out: List[str] = []
        seen = set()
        for rx in self._res:
            for m in rx.findall(text):
                frag = m if isinstance(m, str) else m[0]
                if frag not in seen:
                    seen.add(frag)
                    out.append(frag)
        return out

    def first(self, text: str) -> str | None:
        found = self.find(text)
        return found[0] if found else None
