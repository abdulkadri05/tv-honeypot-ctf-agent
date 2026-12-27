from __future__ import annotations
import json
import urllib.error
import urllib.request
from typing import List, Dict

class LLMError(RuntimeError):
    pass

class Ollama:

    def __init__(self, url: str, model: str, temperature: float, num_ctx: int, timeout: int=300):
        self.url = url.rstrip('/')
        self.model = model
        self.temperature = temperature
        self.num_ctx = num_ctx
        self.timeout = timeout

    def chat(self, messages: List[Dict[str, str]]) -> str:
        body = json.dumps({'model': self.model, 'messages': messages, 'stream': False, 'options': {'temperature': self.temperature, 'num_ctx': self.num_ctx}}).encode('utf-8')
        req = urllib.request.Request(self.url + '/api/chat', data=body, headers={'Content-Type': 'application/json'})
        try:
            with urllib.request.urlopen(req, timeout=self.timeout) as resp:
                data = json.loads(resp.read().decode('utf-8'))
        except urllib.error.URLError as e:
            raise LLMError(f'Could not reach Ollama at {self.url}. Is it running (`ollama serve`) and is the model pulled (`ollama pull {self.model}`)?  [{e}]')
        except (json.JSONDecodeError, KeyError) as e:
            raise LLMError(f'Unexpected reply from Ollama: {e}')
        msg = data.get('message', {})
        content = msg.get('content', '')
        if not content:
            raise LLMError('Ollama returned an empty message.')
        return content

    def available(self) -> bool:
        try:
            req = urllib.request.Request(self.url + '/api/tags')
            with urllib.request.urlopen(req, timeout=10) as resp:
                tags = json.loads(resp.read().decode('utf-8'))
            names = [m.get('name', '') for m in tags.get('models', [])]
            return any((n == self.model or n.split(':')[0] == self.model.split(':')[0] for n in names))
        except Exception:
            return False
