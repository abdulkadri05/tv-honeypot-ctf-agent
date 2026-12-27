from __future__ import annotations
import os
from dataclasses import dataclass, field
from typing import List
_TEXT_EXT = {'.txt', '.md', '.json', '.py', '.c', '.js', '.html', '.php', '.log', '.csv', '.yaml', '.yml'}

@dataclass
class Challenge:
    name: str
    description: str = ''
    files_dir: str | None = None
    files: List[str] = field(default_factory=list)
    remote: str | None = None
    previews: dict = field(default_factory=dict)

    @classmethod
    def load(cls, path: str | None, description: str='', remote: str | None=None, name: str | None=None) -> 'Challenge':
        files: List[str] = []
        previews: dict = {}
        files_dir = None
        if path:
            path = os.path.abspath(path)
            if not os.path.isdir(path):
                raise ValueError(f'Challenge folder not found: {path}')
            files_dir = path
            for entry in sorted(os.listdir(path)):
                full = os.path.join(path, entry)
                if os.path.isfile(full):
                    files.append(entry)
                    ext = os.path.splitext(entry)[1].lower()
                    if ext in _TEXT_EXT and os.path.getsize(full) <= 4096:
                        try:
                            previews[entry] = open(full, encoding='utf-8', errors='replace').read()
                        except OSError:
                            pass
            if not description:
                for cand in ('README', 'README.md', 'challenge.txt', 'description.txt'):
                    if cand in previews:
                        description = previews[cand]
                        break
        if not (path or description or remote):
            raise ValueError('Give at least one of: a challenge folder, --desc, or --remote.')
        return cls(name=name or (os.path.basename(path) if path else 'challenge'), description=description.strip(), files_dir=files_dir, files=files, remote=remote, previews=previews)
