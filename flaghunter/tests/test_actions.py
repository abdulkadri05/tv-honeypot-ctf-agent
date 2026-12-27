import unittest
from ctfagent.actions import parse

class T(unittest.TestCase):

    def test_run(self):
        a = parse('thinking...\n```action\nRUN\nls -la /ctf/files\n```')
        self.assertEqual(a.kind, 'run')
        self.assertEqual(a.payload, 'ls -la /ctf/files')

    def test_submit(self):
        a = parse('```action\nSUBMIT\nflag{x}\n```')
        self.assertEqual(a.kind, 'submit')
        self.assertEqual(a.payload, 'flag{x}')

    def test_give_up(self):
        self.assertEqual(parse('```action\nGIVE_UP\n```').kind, 'give_up')

    def test_bare_bash(self):
        a = parse("let's look\n```bash\nstrings bin | head\n```")
        self.assertEqual(a.kind, 'run')
        self.assertEqual(a.payload, 'strings bin | head')

    def test_last_block_wins(self):
        a = parse('```action\nRUN\nfirst\n```\nmore\n```action\nRUN\nsecond\n```')
        self.assertEqual(a.payload, 'second')

    def test_bare_give_up(self):
        self.assertEqual(parse("I don't see a way in.\nGIVE_UP").kind, 'give_up')

    def test_bare_run(self):
        a = parse('Let me check.\nRUN curl http://x/')
        self.assertEqual(a.kind, 'run')
        self.assertEqual(a.payload, 'curl http://x/')

    def test_bare_submit(self):
        a = parse('Found it.\nSUBMIT flag{y}')
        self.assertEqual(a.kind, 'submit')
        self.assertEqual(a.payload, 'flag{y}')

    def test_none(self):
        self.assertEqual(parse('no action at all').kind, 'none')
if __name__ == '__main__':
    unittest.main()
