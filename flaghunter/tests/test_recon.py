import unittest
from ctfagent.recon import sweep
from ctfagent.sandbox import Result

class FakeBox:

    def __init__(self, out):
        self._out = out
        self.cmds = []

    def exec(self, cmd):
        self.cmds.append(cmd)
        return Result(self._out, 0, False)

class T(unittest.TestCase):

    def test_parses_open_ports(self):
        box = FakeBox('2222 open SSH-2.0-OpenSSH_8.2p1\n8080 open \n2121 open 220 ProFTPD')
        out = sweep(box, '192.0.2.10', [22, 2121, 2222, 8080])
        self.assertIn('2222 open SSH-2.0-OpenSSH_8.2p1', out)
        self.assertIn('8080 open', out)
        self.assertIn('2121 open 220 ProFTPD', out)

    def test_sends_host_and_ports(self):
        box = FakeBox('')
        sweep(box, 'host.example', [22, 80])
        self.assertIn('host.example 22,80', box.cmds[0])

    def test_empty(self):
        self.assertEqual(sweep(FakeBox('nothing here'), 'h', [1]), '')
if __name__ == '__main__':
    unittest.main()
