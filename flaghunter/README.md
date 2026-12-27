# flaghunter

An autonomous CTF solver. A local model reasons about a challenge and runs its commands inside a Docker
sandbox, looping until it finds the flag.

For sanctioned CTF challenges and lab targets only. The agent runs model-generated commands, which is
exactly why they run in an isolated container and never on the host.

## How it works

```
         local model (Ollama)
   reason -> one action: RUN / SUBMIT / GIVE_UP
                     |
              Docker sandbox            open ports + command output
        /ctf/files (read-only)   -->    fed back to the model
        /ctf/work  (writable)          flag patterns watch every reply
```

- `recon.py` — for a remote target, a quick connect-scan runs first and the open ports go into the
  model's context, so it spreads across services instead of hammering the first one.
- `agent.py` — the loop. One action per turn, re-prompts on a bad reply, stops as soon as a flag appears.
- `sandbox.py` — one container per solve, commands run with a timeout.
- `actions.py` — pulls the single action out of the model's reply, tolerant of format drift.
- `llm.py` — Ollama client.
- `flag.py` — configurable flag patterns.

## Setup (macOS)

```
brew install ollama && ollama serve &
ollama pull qwen2.5-coder:7b

docker build -t flaghunter:latest docker/

pip install -e .
flaghunter doctor
```

## Use

```
flaghunter solve ./challenge_folder                 # files only (no network)
flaghunter solve ./web_chal --remote host:port      # remote target
flaghunter solve --desc "decode this: ..." --categories crypto
```

Every run streams its progress and saves a transcript to `runs/`.

## Limits

- Runs a 7B local model, so it's a prototype: easy and medium challenges, inconsistent on hard ones.
- `prompts.py` is the place to make it sharper.

## Tests

```
python -m unittest discover -s tests
```
