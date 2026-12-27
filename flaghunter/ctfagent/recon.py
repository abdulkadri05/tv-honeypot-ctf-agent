from __future__ import annotations
import base64
from typing import List
from .sandbox import Sandbox
_SCAN = '\nimport socket, sys\nhost = sys.argv[1]\nfor p in (int(x) for x in sys.argv[2].split(",")):\n    try:\n        s = socket.create_connection((host, p), timeout=1.0)\n    except OSError:\n        continue\n    s.settimeout(1.0)\n    banner = ""\n    try:\n        banner = s.recv(80).decode("latin1", "replace").replace("\\r", " ").replace("\\n", " ").strip()\n    except OSError:\n        pass\n    s.close()\n    print("%d open %s" % (p, banner))\n'

def sweep(box: Sandbox, host: str, ports: List[int]) -> str:
    blob = base64.b64encode(_SCAN.encode()).decode()
    plist = ','.join((str(p) for p in ports))
    cmd = f'echo {blob} | base64 -d > /ctf/work/.scan.py && python3 /ctf/work/.scan.py {host} {plist}'
    res = box.exec(cmd)
    return '\n'.join((l for l in res.output.splitlines() if l.strip().endswith('open') or ' open ' in l))
