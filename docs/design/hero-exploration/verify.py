"""Check deliverable completeness, SVG provenance mappings and contrast pairs."""
from pathlib import Path
import json
import xml.etree.ElementTree as ET

root = Path(__file__).parent
assets = json.loads((root/'assets.json').read_text(encoding='utf-8'))
assert len(assets) == len({a['id'] for a in assets}) == 5
total = 0
for a in assets:
    path = root/a['file']
    data = path.read_bytes()
    assert len(data) == a['bytes'] < 1024
    tree = ET.fromstring(data)
    assert tree.attrib['viewBox'] == '0 0 52 56'
    assert not any(e.tag.endswith('script') or any('href' in k for k in e.attrib) for e in tree.iter())
    assert a['source'] and a['provenance'] and a['rightsReview'] and a['fallback']
    total += len(data)
page = (root/'selected-b.html').read_text(encoding='utf-8')
assert '<link rel="stylesheet"' not in page and '<img ' not in page
assert page.count('<li>') == 4
for label in ['비밀 스승','비밀 연인','짝사랑','원수']:
    assert label in page
for name in ['desktop-light','desktop-dark','mobile-light','mobile-dark','320-dark','fallback']:
    assert (root/f'previews/selected-b-{name}.png').read_bytes().startswith(b'\x89PNG')

def lum(h):
    rgb = [int(h[i:i+2], 16)/255 for i in (1,3,5)]
    rgb = [x/12.92 if x <= .04045 else ((x+.055)/1.055)**2.4 for x in rgb]
    return sum(a*b for a,b in zip(rgb, [.2126,.7152,.0722]))

def contrast(a,b):
    x,y = sorted([lum(a),lum(b)])
    return (y+.05)/(x+.05)

for mode,bg,card,ink,mute,colors in [
    ('light','#fbfbfc','#ffffff','#16161a','#5d5f69',['#c2368a','#c9302c','#6b6e78']),
    ('dark','#0f1014','#1d2029','#ececf1','#b5b7c1',['#e24d8b','#eb6263','#a3a6b1'])]:
    text_min = min(contrast(c,b) for c in [ink,mute] for b in [bg,card])
    line_min = min(contrast(c,b) for c in colors for b in [bg,card])
    assert text_min >= 4.5 and line_min >= 3
    print(f'{mode}: minimum text {text_min:.2f}:1; relationship graphic {line_min:.2f}:1')
print(f'PASS: 5 mapped SVG assets, {total} bytes total; 6 selected previews; four mobile relationships')
