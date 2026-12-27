from __future__ import annotations
import shutil
import subprocess
import uuid
from dataclasses import dataclass

class SandboxError(RuntimeError):
    pass

@dataclass
class Result:
    output: str
    exit_code: int
    timed_out: bool

class Sandbox:

    def __init__(self, image: str, files_dir: str | None, network: str, mem_limit: str, cpus: str, command_timeout: int, max_output: int):
        self.image = image
        self.files_dir = files_dir
        self.network = network
        self.mem_limit = mem_limit
        self.cpus = cpus
        self.command_timeout = command_timeout
        self.max_output = max_output
        self.name = 'flaghunter-' + uuid.uuid4().hex[:10]
        self._up = False

    def __enter__(self) -> 'Sandbox':
        if not shutil.which('docker'):
            raise SandboxError('Docker not found. Install Docker Desktop and run it, then try again.')
        self._check_image()
        cmd = ['docker', 'run', '-d', '--rm', '--name', self.name, '--network', self.network, '--memory', self.mem_limit, '--cpus', self.cpus, '--pids-limit', '512', '--cap-drop', 'ALL', '--security-opt', 'no-new-privileges', '-w', '/ctf/work']
        if self.files_dir:
            cmd += ['-v', f'{self.files_dir}:/ctf/files:ro']
        cmd += [self.image, 'sleep', 'infinity']
        try:
            subprocess.run(cmd, check=True, capture_output=True, text=True, timeout=60)
        except subprocess.CalledProcessError as e:
            raise SandboxError(f'Could not start the sandbox: {e.stderr.strip()}')
        self._up = True
        self.exec('mkdir -p /ctf/work')
        return self

    def __exit__(self, *exc):
        if self._up:
            subprocess.run(['docker', 'rm', '-f', self.name], capture_output=True, text=True)
            self._up = False

    def _check_image(self):
        got = subprocess.run(['docker', 'image', 'inspect', self.image], capture_output=True, text=True)
        if got.returncode != 0:
            raise SandboxError(f"The sandbox image '{self.image}' is missing. Build it once with:\n  docker build -t {self.image} docker/")

    def exec(self, command: str) -> Result:
        if not self._up:
            raise SandboxError('Sandbox is not running.')
        try:
            done = subprocess.run(['docker', 'exec', self.name, 'bash', '-lc', command], capture_output=True, text=True, timeout=self.command_timeout)
        except subprocess.TimeoutExpired:
            return Result(f'[timed out after {self.command_timeout}s]', 124, True)
        out = (done.stdout or '') + (done.stderr or '')
        if len(out) > self.max_output:
            out = out[:self.max_output] + f'\n[... output truncated at {self.max_output} chars]'
        return Result(out, done.returncode, False)
