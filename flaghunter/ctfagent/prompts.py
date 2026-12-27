from __future__ import annotations
from typing import List
PROTOCOL = "You are flaghunter, an autonomous Capture-The-Flag solver. You work ONLY on sanctioned CTF\nchallenges in an isolated Docker sandbox. Your goal is to find the flag.\n\nThink briefly, then end EVERY reply with exactly ONE action, as a fenced block:\n\n```action\nRUN\n<a single shell command to run in the sandbox>\n```\n\nor, when you have the flag:\n\n```action\nSUBMIT\n<the flag>\n```\n\nor, only if truly stuck after real effort:\n\n```action\nGIVE_UP\n```\n\nRules:\n- One action per reply. The command runs in the sandbox and you get its output back as OBSERVATION.\n- The challenge files are at /ctf/files (read-only). Your writable scratch dir is /ctf/work (start there).\n- Installed tools include: python3 + pwntools, file, binwalk, foremost, exiftool, steghide, zsteg,\n  strings, xxd, openssl, objdump, gdb, nc, curl, unzip, john, zbarimg, sqlite3.\n- Prefer small, decisive steps. Read command output before deciding the next one.\n- For a remote target, its address is given below; reach it with nc or curl.\n- A bare command like `USER anonymous` won't reach a service. Pipe input into nc instead, e.g.\n  printf 'USER anonymous\r\nPASS x\r\n' | nc -w 3 HOST 2121\n- If recon lists several services, make a real attempt against the promising ones (a web login, an\n  FTP or SSH login) before you ever consider GIVE_UP. Don't give up with services untried.\n- If one kind of attempt fails a few times (e.g. guessing passwords), switch to a different service\n  rather than repeating it.\n- When you see something that looks like the flag, SUBMIT it exactly.\n"
CATEGORY_HINTS = {'web': 'Web: probe the target with curl, check headers, cookies, robots.txt, and obvious params. Look for SQLi, auth bypass, SSRF, LFI, template injection.', 'crypto': 'Crypto: identify the scheme first. Try classic ciphers, base/hex/rot decodings, XOR, and RSA attacks (small e, shared factors, Wiener) with python+pwntools or openssl.', 'reverse': 'Reverse: start with file and strings, then objdump or gdb. Look for comparisons against the flag and for buried constants.', 'forensics': 'Forensics/misc: run file and binwalk, carve with foremost, inspect metadata (exiftool), check stego (steghide, zsteg), parse pcaps, and decode layered encodings.'}

def system_prompt(categories: List[str]) -> str:
    hints = [CATEGORY_HINTS[c] for c in categories if c in CATEGORY_HINTS]
    extra = '\n\nLikely category guidance:\n- ' + '\n- '.join(hints) if hints else ''
    return PROTOCOL + extra

def challenge_brief(name: str, description: str, files: List[str], remote: str | None) -> str:
    lines = [f'CHALLENGE: {name}']
    if description:
        lines.append(f'DESCRIPTION: {description}')
    if remote:
        lines.append(f'REMOTE TARGET: {remote}')
    if files:
        lines.append('FILES in /ctf/files:')
        lines += [f'  - {f}' for f in files]
    else:
        lines.append('No files provided.')
    lines.append('\nBegin. Start by exploring, then work toward the flag.')
    return '\n'.join(lines)
