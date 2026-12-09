"""Verify local illustration dependencies and mobile exploration deliverables."""
from pathlib import Path
from html.parser import HTMLParser
import json
import struct

root=Path(__file__).parent
class Images(HTMLParser):
    def __init__(self): super().__init__(); self.files=[]
    def handle_starttag(self,tag,attrs):
        if tag=='img': self.files.append(dict(attrs)['src'])

page=(root/'layered-hero.html').read_text(encoding='utf-8')
parser=Images(); parser.feed(page)
assert len(parser.files)==3
for file in parser.files:
    raw=(root/file).read_bytes()
    assert raw[:8]==b'\x89PNG\r\n\x1a\n'
    width,height=struct.unpack('>II',raw[16:24])
    assert width==640 and raw[25]==6, 'Expected RGBA PNG export'
    print(f'{file}: {width}x{height}, {len(raw)} bytes, RGBA')
records=json.loads((root/'cutout-provenance.json').read_text(encoding='utf-8'))
assert len(records)==3 and all(r['prompt'] and r['tool'] for r in records)
for name in ['mobile-map.html','mobile-pager.html']:
    html=(root/name).read_text(encoding='utf-8')
    for label in ['짝사랑','원수','비밀 연인','비밀 스승']: assert label in html
pager=(root/'mobile-pager.html').read_text(encoding='utf-8')
assert pager.count('class="slide"')==4 and 'aria-live="polite"' in pager
assert 's.hidden=i!==active' in pager and 'min-height:44px' in pager
for name in ['layered-desktop-light','layered-hero-1440-dark','layered-hero-390-light','layered-hero-320-dark','mobile-map-390-light','mobile-map-320-dark','mobile-pager-390-light','mobile-pager-320-dark','mobile-pager-keyboard-lover']:
    assert (root/'previews'/f'{name}.png').is_file()
print('PASS: three RGBA exports/provenance records, two complete relationship alternatives, nine core PNG previews')
