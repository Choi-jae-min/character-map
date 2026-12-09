"""Build the selected B review, its editable portraits and provenance manifest."""
import json
import build

root = build.ROOT
asset_dir = root / 'assets'
asset_dir.mkdir(exist_ok=True)
ids = ['baek-muhyeon', 'lea', 'lee-seoha', 'kael', 'marcen']
manifest = []
for i, character_id in enumerate(ids):
    filename = f'{character_id}-portrait-v1.svg'
    svg = build.portrait(i).replace('<svg ', '<svg xmlns="http://www.w3.org/2000/svg" ', 1)
    (asset_dir / filename).write_text(svg, encoding='utf-8')
    manifest.append(dict(id=character_id, name=build.names[i], file=f'assets/{filename}',
        source='build.py:portrait', version=1, creator='Codex design exploration',
        created='2026-12-09', provenance='Original SVG geometry authored in this repository; no external artwork or references',
        rightsReview='Original authored shapes; production approval pending owner review',
        exportOwner='Frontend maintainer (person to assign)', designOwner='Design owner (person to assign)',
        bytes=len(svg.encode('utf-8')), fallback=build.names[i][0]))
(root/'assets.json').write_text(json.dumps(manifest, ensure_ascii=False, indent=2)+'\n', encoding='utf-8')

def avatar(i):
    # Inline SVG means the review page works from disk with no image requests.
    return f'<span class="portrait" aria-hidden="true"><span class="fallback">{build.names[i][0]}</span>{build.portrait(i)}</span>'

mobile = '<section class="portrait-mobile" aria-label="예시 인물 관계"><div class="mobile-heading"><span>이서하를 둘러싼 네 사람</span><small>1부 끝 기준</small></div><div class="mobile-main">'+avatar(2)+'<div><b>이서하</b><small>아카데미 · 주인공</small></div><span class="sample">직접 지어낸 예시</span></div><ul>'
for i, arrow, label, color, secret in [(3,'→','짝사랑','pink',False),(4,'→','원수','red',False),(1,'↔','비밀 연인','neutral',True),(0,'→','비밀 스승','neutral',True)]:
    mobile += f'<li>{avatar(i)}<div class="mobile-person"><b>{build.names[i]}</b><small>{build.affs[i]}</small></div><div class="mobile-relation {color} {"secret" if secret else ""}"><b>{arrow} 이서하</b><span>{label}</span></div></li>'
mobile += '</ul><p class="mobile-key">→ 한쪽 관계　↔ 서로의 관계　점선 · 비밀</p></section>'
page = (root/'b.html').read_text(encoding='utf-8')
start = page.index('<div class="review">')
end = page.index('<header>', start)
page = page[:start]+'''<div class="review"><strong>B 초상화 방향 선택 · 세부 검토용</strong><a href="README.md">계획 문서</a><a href="a.html">초기 탐색 A/B/C</a><button id="fallback-toggle" aria-pressed="false" onclick="const on=document.body.classList.toggle('missing');this.setAttribute('aria-pressed',on)">이미지 없음</button><button id="theme-toggle" aria-pressed="false" onclick="const on=document.body.classList.toggle('dark');this.setAttribute('aria-pressed',on)">밝게 / 어둡게</button></div>'''+page[end:]
page = page.replace('B · 얼굴로 기억하기 / 이름에 얼굴을 더한 작은 인물극', '선택한 방향 B · 얼굴로 기억하는 관계도')
old = '<div class="mobile-rel"><b>카엘 → 이서하 · 짝사랑</b><small>예시 관계 · 1부 끝 기준 · 전체 지도는 넓은 화면에서</small></div>'
page = page.replace(old, mobile)
for i in range(5):
    page = page.replace(f'<span class="portrait">{build.portrait(i)}</span>', avatar(i))
page = page.replace('선택안 · 인물 기억 강화','B 방향 선택 · 세부는 제안').replace('다섯 초상은 탐색용 원본 도형이며 확정 캐릭터 설정이 아니에요.','흑백 초상을 유지해요. 정확한 얼굴·간격·문구의 최종 승인을 뜻하지는 않아요.')
page = page.replace('현재는 지도를 숨겨요. 작은 화면에서는 지도 축소 대신 한 줄 예시를 남기는 안을 비교해요.','초상과 네 관계를 목록으로 재배치해요. 이름·방향·비밀 여부를 생략하지 않는 구현 제안이에요.')
page = page.replace('<link rel="stylesheet" href="styles.css">','<style>'+build.css+'''
body{--pink:#c2368a;--red:#c9302c;--neutral:#6b6e78}body.dark{--pink:#e24d8b;--red:#eb6263;--neutral:#a3a6b1}
.edges path[stroke="#c2368a"]{stroke:var(--pink)}.edges path[stroke="#c9302c"]{stroke:var(--red)}.edges path[stroke="#6b6e78"]{stroke:var(--neutral)}
.edges path[fill="#c2368a"]{fill:var(--pink)}.edges path[fill="#c9302c"]{fill:var(--red)}.edges path[fill="#6b6e78"]{fill:var(--neutral)}
.rel[style*="#c2368a"]{border-color:var(--pink)!important}.rel[style*="#c9302c"]{border-color:var(--red)!important}.rel[style*="#6b6e78"]{border-color:var(--neutral)!important}
.rel i[style*="#c2368a"]{background:var(--pink)!important}.rel i[style*="#c9302c"]{background:var(--red)!important}.rel i[style*="#6b6e78"]{background:var(--neutral)!important}
.review a,.review button{min-height:44px;display:inline-flex;align-items:center}.portrait{position:relative;display:block}.portrait svg{position:relative;display:block}.fallback{position:absolute;inset:0;display:grid;place-items:center;background:#eceef2;color:#343640;font-size:20px;font-weight:700}.missing .portrait svg{visibility:hidden}.portrait-mobile{display:none}.map-note{bottom:0}.time{bottom:-8px}
@media(max-width:640px){.review{gap:2px 10px}.review strong{padding-bottom:4px}.review a,.review button{font-size:11px}.copy p{word-break:keep-all}.portrait-mobile{display:block;width:100%;padding:18px 16px;background:var(--card);border:1px solid var(--line);border-radius:20px;box-shadow:0 8px 25px #16161a08}.mobile-heading{display:flex;justify-content:space-between;gap:10px;color:var(--muted);font-size:11px}.mobile-heading small{font-size:11px;white-space:nowrap}.mobile-main{display:flex;align-items:center;gap:11px;padding:20px 0 16px}.mobile-main>b,.mobile-main b{font-size:19px}.mobile-main small,.mobile-person small{display:block;font-size:10px;color:var(--muted);margin-top:5px}.sample{font-size:10px;color:var(--muted);margin-left:auto;max-width:60px;line-height:1.7}.portrait-mobile ul{padding:0;margin:0;list-style:none}.portrait-mobile li{display:flex;align-items:center;gap:10px;padding:15px 0;border-top:1px solid var(--line)}.portrait-mobile li .portrait{width:36px;height:40px}.mobile-person b{font-size:13px;white-space:nowrap}.mobile-relation{margin-left:auto;min-width:68px;text-align:right}.mobile-relation b{display:block;font-size:12px;font-weight:500}.mobile-relation span{display:inline-block;font-size:12px;border-bottom:2px solid var(--neutral);padding:5px 0 3px}.mobile-relation.pink span{border-color:var(--pink)}.mobile-relation.red span{border-color:var(--red)}.mobile-relation.secret span{border-bottom-style:dashed}.mobile-key{margin:7px 0 0;font-size:10px;color:var(--muted);line-height:1.7}.hero-inner{padding:28px 20px;gap:26px}h1{font-size:32px}.design-label{letter-spacing:0}.notes{padding:20px}.below{padding-top:36px}}
@media(max-width:350px){.hero-inner{padding-left:14px;padding-right:14px}.portrait-mobile{padding:16px 12px}.portrait-mobile li{gap:8px}.mobile-person b{font-size:12px}.mobile-person small{font-size:9px}.sample{display:none}.mobile-heading{font-size:10px}.mobile-heading small{font-size:10px}}
@media(prefers-reduced-motion:reduce){*,*::before,*::after{animation:none!important;transition:none!important;scroll-behavior:auto!important}}
</style>''')
page = page.replace('</body>', '<script>if(new URLSearchParams(location.search).get("theme")==="dark"){document.body.classList.add("dark");document.querySelector("#theme-toggle").setAttribute("aria-pressed","true")}</script></body>')
(root/'selected-b.html').write_text(page, encoding='utf-8')
(root/'index.html').write_text('<!doctype html><html lang="ko"><meta charset="utf-8"><meta http-equiv="refresh" content="0;url=selected-b.html"><title>선택한 B 초상화 시안</title><a href="selected-b.html">선택한 B 시안 열기</a></html>',encoding='utf-8')
