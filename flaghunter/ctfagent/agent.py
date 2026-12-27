from __future__ import annotations
import json
import os
import time
from dataclasses import dataclass
from typing import List, Optional
from .actions import parse
from .challenge import Challenge
from .config import Config
from .flag import FlagFinder
from .llm import Ollama
from .prompts import challenge_brief, system_prompt
from .recon import sweep
from .sandbox import Sandbox

@dataclass
class Outcome:
    solved: bool
    flag: Optional[str]
    steps: int
    reason: str
    transcript_path: Optional[str] = None

class Agent:

    def __init__(self, cfg: Config, categories: List[str], on_event=None):
        self.cfg = cfg
        self.categories = categories
        self.llm = Ollama(cfg.ollama_url, cfg.model, cfg.temperature, cfg.num_ctx)
        self.flags = FlagFinder(cfg.flag_patterns)
        self.on_event = on_event or (lambda kind, text: None)

    def solve(self, ch: Challenge, run_dir: str | None=None) -> Outcome:
        messages = [{'role': 'system', 'content': system_prompt(self.categories)}, {'role': 'user', 'content': challenge_brief(ch.name, ch.description, ch.files, ch.remote)}]
        if ch.previews:
            seed = '\n\n'.join((f'--- {n} ---\n{c[:1500]}' for n, c in ch.previews.items()))
            messages.append({'role': 'user', 'content': 'Previews of small files:\n' + seed})
        transcript = []
        with Sandbox(self.cfg.image, ch.files_dir, self.cfg.network, self.cfg.mem_limit, self.cfg.cpus, self.cfg.command_timeout, self.cfg.max_observation_chars) as box:
            if ch.remote and self.cfg.recon:
                host = ch.remote.split(':')[0]
                report = sweep(box, host, self.cfg.recon_ports)
                if report:
                    self.on_event('recon', report)
                    messages.append({'role': 'user', 'content': 'Automated recon of ' + host + ' found these open services (port, banner):\n' + report + "\nProbe the service that best fits the challenge; don't fixate on one."})
            for step in range(1, self.cfg.max_steps + 1):
                reply = self.llm.chat(messages)
                self.on_event('think', reply)
                transcript.append({'role': 'assistant', 'content': reply})
                messages.append({'role': 'assistant', 'content': reply})
                found = self.flags.first(reply)
                action = parse(reply)
                if action.kind == 'submit':
                    flag = self.flags.first(action.payload) or self.flags.first(reply) or found
                    if flag:
                        return self._finish(True, flag, step, 'submitted', transcript, run_dir)
                    return self._finish(False, None, step, 'stopped without a valid flag', transcript, run_dir)
                if action.kind == 'give_up':
                    return self._finish(False, None, step, 'agent gave up', transcript, run_dir)
                if action.kind == 'none':
                    messages.append({'role': 'user', 'content': 'No valid action found. End your reply with one ```action block (RUN/SUBMIT/GIVE_UP).'})
                    continue
                self.on_event('run', action.payload)
                result = box.exec(action.payload)
                self.on_event('output', result.output)
                transcript.append({'role': 'command', 'content': action.payload, 'output': result.output})
                flag = self.flags.first(result.output)
                if flag:
                    return self._finish(True, flag, step, 'flag seen in output', transcript, run_dir)
                messages.append({'role': 'user', 'content': f'OBSERVATION (exit {result.exit_code}):\n{result.output}'})
        return self._finish(False, None, self.cfg.max_steps, 'ran out of steps', transcript, run_dir)

    def _finish(self, solved, flag, steps, reason, transcript, run_dir) -> Outcome:
        path = None
        if run_dir:
            os.makedirs(run_dir, exist_ok=True)
            path = os.path.join(run_dir, f'transcript-{int(time.time())}.json')
            with open(path, 'w', encoding='utf-8') as f:
                json.dump({'solved': solved, 'flag': flag, 'steps': steps, 'reason': reason, 'transcript': transcript}, f, indent=2)
        self.on_event('done', flag or reason)
        return Outcome(solved, flag, steps, reason, path)
