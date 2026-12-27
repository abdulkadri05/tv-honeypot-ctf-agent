from __future__ import annotations
import argparse
import sys
from .agent import Agent
from .challenge import Challenge
from .config import Config
CATS = ['web', 'crypto', 'reverse', 'forensics']
GREY, BOLD, GREEN, RED, DIM, RESET = ('\x1b[90m', '\x1b[1m', '\x1b[32m', '\x1b[31m', '\x1b[2m', '\x1b[0m')

def _printer():

    def on_event(kind, text):
        if kind == 'recon':
            print(f'{BOLD}recon:{RESET}')
            for s2 in text.splitlines():
                print(f'  {GREEN}{s2}{RESET}')
        elif kind == 'think':
            line = text.strip().splitlines()[0] if text.strip() else ''
            print(f'{GREY}· {line[:100]}{RESET}')
        elif kind == 'run':
            print(f'{BOLD}$ {text.strip()[:200]}{RESET}')
        elif kind == 'output':
            snippet = text.strip().splitlines()[:6]
            for s in snippet:
                print(f'{DIM}  {s[:160]}{RESET}')
        elif kind == 'done':
            print(f'{DIM}  …{RESET}')
    return on_event

def main(argv=None) -> int:
    p = argparse.ArgumentParser(prog='flaghunter', description='Autonomous CTF solver (local LLM + Docker).')
    sub = p.add_subparsers(dest='cmd', required=True)
    s = sub.add_parser('solve', help='Solve a challenge.')
    s.add_argument('folder', nargs='?', help='Folder with the challenge files.')
    s.add_argument('--remote', help='Remote target, host:port.')
    s.add_argument('--desc', default='', help='Challenge description.')
    s.add_argument('--name', help='Challenge name (for the transcript).')
    s.add_argument('--categories', default='auto', help="Comma list from web,crypto,reverse,forensics; 'auto' uses all.")
    s.add_argument('--config', help='Path to a config file (YAML or JSON).')
    s.add_argument('--model', help='Override the Ollama model.')
    s.add_argument('--max-steps', type=int, help='Override the step limit.')
    s.add_argument('--network', choices=['none', 'bridge'], help='Sandbox network.')
    s.add_argument('--runs-dir', default='runs', help='Where to save transcripts.')
    s.add_argument('--quiet', action='store_true', help="Don't stream progress.")
    sub.add_parser('doctor', help='Check Ollama, the model and Docker.')
    args = p.parse_args(argv)
    cfg = Config.load(getattr(args, 'config', None))
    if args.cmd == 'doctor':
        return _doctor(cfg)
    if args.model:
        cfg.model = args.model
    if args.max_steps:
        cfg.max_steps = args.max_steps
    if args.network:
        cfg.network = args.network
    elif args.folder and (not args.remote):
        cfg.network = 'none'
    cats = CATS if args.categories == 'auto' else [c.strip() for c in args.categories.split(',') if c.strip()]
    try:
        ch = Challenge.load(args.folder, args.desc, args.remote, args.name)
    except ValueError as e:
        print(f'{RED}{e}{RESET}')
        return 2
    agent = Agent(cfg, cats, on_event=None if args.quiet else _printer())
    print(f"{BOLD}flaghunter{RESET}  model={cfg.model}  categories={','.join(cats)}  net={cfg.network}")
    print(f"challenge: {ch.name}  files={len(ch.files)}  remote={ch.remote or '-'}\n")
    try:
        out = agent.solve(ch, run_dir=args.runs_dir)
    except Exception as e:
        print(f'{RED}Stopped: {e}{RESET}')
        return 1
    print()
    if out.solved:
        print(f'{GREEN}{BOLD}FLAG: {out.flag}{RESET}  (in {out.steps} steps)')
    else:
        print(f'{RED}No flag: {out.reason}{RESET}  (after {out.steps} steps)')
    if out.transcript_path:
        print(f'{DIM}transcript: {out.transcript_path}{RESET}')
    return 0 if out.solved else 1

def _doctor(cfg: Config) -> int:
    import shutil
    from .llm import Ollama
    ok = True
    llm = Ollama(cfg.ollama_url, cfg.model, cfg.temperature, cfg.num_ctx)
    if llm.available():
        print(f"{GREEN}ok{RESET}  Ollama reachable and model '{cfg.model}' is pulled")
    else:
        ok = False
        print(f'{RED}no{RESET}  Ollama/model: run `ollama serve` and `ollama pull {cfg.model}`')
    if shutil.which('docker'):
        import subprocess
        got = subprocess.run(['docker', 'image', 'inspect', cfg.image], capture_output=True)
        if got.returncode == 0:
            print(f"{GREEN}ok{RESET}  Docker and image '{cfg.image}'")
        else:
            ok = False
            print(f"{RED}no{RESET}  image '{cfg.image}': build with `docker build -t {cfg.image} docker/`")
    else:
        ok = False
        print(f'{RED}no{RESET}  Docker not found; install Docker Desktop')
    return 0 if ok else 1
if __name__ == '__main__':
    sys.exit(main())
