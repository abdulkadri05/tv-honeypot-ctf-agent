from __future__ import annotations
import re
from dataclasses import dataclass
_BLOCK = re.compile('```(?:action)?\\s*\\n(.*?)```', re.DOTALL | re.IGNORECASE)
_BASH = re.compile('```(?:bash|sh)?\\s*\\n(.*?)```', re.DOTALL)
_VERB = re.compile('^\\s*(RUN|SUBMIT|GIVE[_ ]?UP)\\b[:\\s]*(.*)$', re.IGNORECASE | re.MULTILINE)

@dataclass
class Action:
    kind: str
    payload: str = ''

def _from_body(body: str) -> Action | None:
    lines = body.strip().splitlines()
    if not lines:
        return None
    verb = lines[0].strip().lower()
    rest = '\n'.join(lines[1:]).strip()
    if verb.startswith('run'):
        return Action('run', rest or verb[3:].strip())
    if verb.startswith('submit'):
        return Action('submit', rest or verb[6:].strip())
    if verb.startswith('give'):
        return Action('give_up')
    return Action('run', body.strip())

def parse(reply: str) -> Action:
    if not reply:
        return Action('none')
    blocks = _BLOCK.findall(reply)
    if blocks:
        a = _from_body(blocks[-1])
        if a:
            return a
    bash = _BASH.findall(reply)
    if bash:
        return Action('run', bash[-1].strip())
    matches = list(_VERB.finditer(reply))
    if matches:
        m = matches[-1]
        verb = m.group(1).lower().replace(' ', '_')
        payload = m.group(2).strip()
        if verb.startswith('run'):
            after = reply[m.end():].strip().split('\n\n')[0].strip()
            return Action('run', payload or after)
        if verb.startswith('submit'):
            return Action('submit', payload)
        return Action('give_up')
    return Action('none')
