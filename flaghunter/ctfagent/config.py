from __future__ import annotations
import json
import os
from dataclasses import dataclass, field, asdict
from typing import List
DEFAULTS = {'ollama_url': 'http://localhost:11434', 'model': 'qwen2.5-coder:7b', 'temperature': 0.2, 'num_ctx': 8192, 'max_steps': 40, 'command_timeout': 120, 'max_observation_chars': 6000, 'recon': True, 'recon_ports': [21, 22, 23, 25, 80, 443, 1337, 2121, 2222, 2323, 3306, 5432, 6379, 8000, 8080, 8443, 9001, 31337], 'flag_patterns': ['[A-Za-z0-9_]{2,16}\\{[^}\\r\\n]{1,256}\\}'], 'image': 'flaghunter:latest', 'network': 'bridge', 'mem_limit': '2g', 'cpus': '2'}

@dataclass
class Config:
    ollama_url: str = DEFAULTS['ollama_url']
    model: str = DEFAULTS['model']
    temperature: float = DEFAULTS['temperature']
    num_ctx: int = DEFAULTS['num_ctx']
    max_steps: int = DEFAULTS['max_steps']
    command_timeout: int = DEFAULTS['command_timeout']
    max_observation_chars: int = DEFAULTS['max_observation_chars']
    recon: bool = DEFAULTS['recon']
    recon_ports: List[int] = field(default_factory=lambda: list(DEFAULTS['recon_ports']))
    flag_patterns: List[str] = field(default_factory=lambda: list(DEFAULTS['flag_patterns']))
    image: str = DEFAULTS['image']
    network: str = DEFAULTS['network']
    mem_limit: str = DEFAULTS['mem_limit']
    cpus: str = DEFAULTS['cpus']

    @classmethod
    def load(cls, path: str | None=None) -> 'Config':
        data = dict(DEFAULTS)
        if path and os.path.exists(path):
            text = open(path, encoding='utf-8').read()
            loaded = None
            try:
                import yaml
                loaded = yaml.safe_load(text)
            except Exception:
                try:
                    loaded = json.loads(text)
                except Exception:
                    loaded = None
            if isinstance(loaded, dict):
                data.update({k: v for k, v in loaded.items() if k in DEFAULTS})
        return cls(**data)

    def to_dict(self):
        return asdict(self)
