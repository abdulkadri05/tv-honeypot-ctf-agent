import unittest
from ctfagent.flag import FlagFinder

class T(unittest.TestCase):

    def setUp(self):
        self.f = FlagFinder(['[A-Za-z0-9_]{2,16}\\{[^}\\r\\n]{1,256}\\}'])

    def test_basic(self):
        self.assertEqual(self.f.first('here is flag{hello_world}!'), 'flag{hello_world}')

    def test_custom_prefix(self):
        self.assertEqual(self.f.first('HTB{a_b_c}'), 'HTB{a_b_c}')

    def test_none(self):
        self.assertIsNone(self.f.first('no flag here {}'))

    def test_dedupe_order(self):
        self.assertEqual(self.f.find('flag{a} flag{b} flag{a}'), ['flag{a}', 'flag{b}'])

    def test_no_newline_inside(self):
        self.assertIsNone(self.f.first('flag{line1\nline2}'))
if __name__ == '__main__':
    unittest.main()
