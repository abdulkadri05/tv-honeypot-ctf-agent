import os, tempfile, unittest
from ctfagent.agent import Agent
from ctfagent.challenge import Challenge
from ctfagent.config import Config
import ctfagent.agent as agentmod

class FakeBox:

    def __init__(self, outputs):
        self.outputs = outputs
        self.calls = []

    def __enter__(self):
        return self

    def __exit__(self, *a):
        pass

    def exec(self, cmd):
        self.calls.append(cmd)
        from ctfagent.sandbox import Result
        return Result(self.outputs.get(cmd.strip(), '(no output)'), 0, False)

class FakeLLM:

    def __init__(self, replies):
        self.replies = list(replies)
        self.seen = []

    def chat(self, messages):
        self.seen.append(messages[-1]['content'])
        return self.replies.pop(0)

class T(unittest.TestCase):

    def _agent(self, replies, outputs):
        cfg = Config()
        a = Agent(cfg, ['forensics'])
        a.llm = FakeLLM(replies)
        box = FakeBox(outputs)
        agentmod.Sandbox = lambda *args, **kw: box
        return (a, box)

    def test_finds_flag_in_output(self):
        replies = ['Let me look.\n```action\nRUN\nstrings secret.bin\n```', 'Interesting.\n```action\nRUN\ncat note\n```']
        outputs = {'strings secret.bin': 'junk\nflag{carved_from_strings}\nmore'}
        a, box = self._agent(replies, outputs)
        with tempfile.TemporaryDirectory() as d:
            out = a.solve(Challenge(name='c', files=['secret.bin']), run_dir=d)
            self.assertTrue(out.solved)
            self.assertEqual(out.flag, 'flag{carved_from_strings}')
            self.assertEqual(box.calls, ['strings secret.bin'])
            self.assertTrue(os.path.exists(out.transcript_path))

    def test_submit(self):
        a, _ = self._agent(['Got it.\n```action\nSUBMIT\nflag{by_submit}\n```'], {})
        out = a.solve(Challenge(name='c'))
        self.assertTrue(out.solved)
        self.assertEqual(out.flag, 'flag{by_submit}')

    def test_submit_without_flag_not_solved(self):
        a, _ = self._agent(["I'm done.\n```action\nSUBMIT\nI give up, nothing here\n```"], {})
        out = a.solve(Challenge(name='c'))
        self.assertFalse(out.solved)
        self.assertIsNone(out.flag)

    def test_runs_out(self):
        cfg = Config()
        cfg.max_steps = 2
        a = Agent(cfg, ['web'])
        a.llm = FakeLLM(['```action\nRUN\necho hi\n```'] * 2)
        agentmod.Sandbox = lambda *x, **k: FakeBox({})
        out = a.solve(Challenge(name='c', remote='h:1'))
        self.assertFalse(out.solved)
        self.assertEqual(out.reason, 'ran out of steps')

    def test_reprompt_on_no_action(self):
        a, box = self._agent(['I am thinking but gave no action.', 'Now:\n```action\nSUBMIT\nflag{ok}\n```'], {})
        out = a.solve(Challenge(name='c'))
        self.assertTrue(out.solved)

    def test_recon_seeds_remote(self):
        from ctfagent.config import Config
        cfg = Config()
        cfg.max_steps = 1
        cfg.recon_ports = [2121, 2222, 8080]
        a = Agent(cfg, ['web'])
        a.llm = FakeLLM(['```action\nGIVE_UP\n```'])
        box = FakeBox({})
        box._out = '2222 open SSH-2.0-OpenSSH\n8080 open '

        def ex(cmd):
            box.calls.append(cmd)
            from ctfagent.sandbox import Result
            return Result(box._out, 0, False)
        box.exec = ex
        agentmod.Sandbox = lambda *x, **k: box
        seen = []
        a.on_event = lambda kind, text: seen.append(kind)
        a.solve(Challenge(name='c', remote='192.0.2.10:8080'))
        self.assertIn('recon', seen)
if __name__ == '__main__':
    unittest.main()
