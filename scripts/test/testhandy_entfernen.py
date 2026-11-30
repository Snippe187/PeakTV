"""Removes the test phone from PeakTV Cast's pairing file (the newest token belongs to it)."""
import sys, re
x = open(sys.argv[1], encoding='utf-8').read()
def fix(m):
    t = [v for v in m.group(1).split(',') if v]
    return '<string name="tokens">%s</string>' % ','.join(t[:-1])
had = 'Testhandy' in x
if had:
    x = re.sub(r'<string name="tokens">(.*?)</string>', fix, x, flags=re.S)
    x = re.sub(r'<string name="recents">(.*?)</string>', lambda m: '<string name="recents">%s</string>' % '\n'.join(l for l in m.group(1).split('\n') if not l.startswith('Testhandy')), x, flags=re.S)
open(sys.argv[1], 'w', encoding='utf-8', newline='\n').write(x)
print('Testhandy entfernt' if had else 'kein Testhandy vorhanden', '| gekoppelte Geraete:', len([v for v in re.search(r'<string name="tokens">(.*?)</string>', x, re.S).group(1).split(',') if v]))
