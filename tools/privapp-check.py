#!/usr/bin/env python3
"""AMTG: check that every platform privileged permission requested by a priv-app is allowlisted
in a privapp-permissions XML on the same partition (ro.control_privapp_permissions=enforce
otherwise makes system_server throw at boot).
Usage: privapp-check.py --framework framework-res.apk --xml PART:file.xml ... --apk PART:file.apk ...
PART = product | system_ext | system. Run with python3 -I."""
import re, subprocess, sys, xml.etree.ElementTree as ET
import os
AAPT2 = os.environ.get('AAPT2', 'out/host/linux-x86/bin/aapt2')  # default: run from the tree top
def xmltree(apk):
    return subprocess.run([AAPT2, 'dump', 'xmltree', '--file', 'AndroidManifest.xml', apk],
                          capture_output=True, text=True, check=True).stdout
def platform_privileged(fw):
    perms, cur = {}, None
    for line in xmltree(fw).splitlines():
        s = line.strip()
        if s.startswith('E: '):
            cur = 'perm' if s.startswith('E: permission ') else None; name = None
        elif cur == 'perm' and ':name(' in s:
            name = re.search(r'="([^"]+)"', s).group(1); perms[name] = 0; last = name
        elif cur == 'perm' and ':protectionLevel(' in s:
            m = re.search(r'=\(type 0x11\)0x([0-9a-f]+)|=(0x[0-9a-f]+)', s)
            v = int(m.group(1), 16) if m.group(1) else int(m.group(2), 16)
            perms[last] = v
    return {p for p, v in perms.items() if v & 0x10}
def apk_info(apk):
    pkg, used, cur = None, set(), None
    for line in xmltree(apk).splitlines():
        s = line.strip()
        if s.startswith('E: '): cur = s.split()[1]
        elif cur == 'manifest' and s.startswith('A: package='):
            pkg = re.search(r'="([^"]+)"', s).group(1)
        elif cur in ('uses-permission', 'uses-permission-sdk-23') and ':name(' in s:
            used.add(re.search(r'="([^"]+)"', s).group(1))
    return pkg, used
def main(a):
    fw, xmls, apks = None, [], []
    it = iter(a)
    for k in it:
        v = next(it)
        if k == '--framework': fw = v
        elif k == '--xml': xmls.append(v.split(':', 1))
        elif k == '--apk': apks.append(v.split(':', 1))
    priv = platform_privileged(fw)
    allow = {}
    for part, f in xmls:
        for e in ET.parse(f).getroot().iter('privapp-permissions'):
            d = allow.setdefault((part, e.get('package')), set())
            d.update(p.get('name') for p in e.iter('permission'))
            d.update(p.get('name') for p in e.iter('deny-permission'))  # explicit deny = no violation
    bad = 0
    for part, apk in apks:
        pkg, used = apk_info(apk)
        need = sorted(used & priv); have = allow.get((part, pkg), set())
        miss = [p for p in need if p not in have]
        print(f'{"MISSING" if miss else "ok":7} {part}:{pkg} privileged-requested={len(need)} allowlisted={len(have)}')
        for p in miss: print('        -', p)
        bad += len(miss)
    print(f'platform privileged perms: {len(priv)}; total missing: {bad}')
    return 1 if bad else 0
sys.exit(main(sys.argv[1:]))
