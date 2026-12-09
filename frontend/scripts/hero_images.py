"""홈 첫 화면 인물 그림을 배포용으로 줄인다 (docs/DESIGN.md 14장).

원본(docs/design/hero-exploration/assets/cutouts/*-v1.png)은 그대로 두고,
320·640px 투명 WebP와 PNG fallback을 frontend/public/hero/characters/에 만든다.

    python -m pip install pillow   # 13 이상, WebP 지원
    python frontend/scripts/hero_images.py

그림을 바꾸면 VERSION을 올려 파일 이름(캐시)을 새로 하고 HeroCast.tsx도 같이 고친다.
"""
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / 'docs/design/hero-exploration/assets/cutouts'
OUT = ROOT / 'frontend/public/hero/characters'
NAMES = ('seoha', 'kael', 'lea')
VERSION = 'v1'
WIDTHS = (320, 640)
WEBP_QUALITY = 80


def export(name: str) -> list[Path]:
    src = Image.open(SRC / f'{name}-{VERSION}.png').convert('RGBA')
    files = []
    for w in WIDTHS:
        h = round(src.height * w / src.width)
        # Pillow는 RGBA를 미리 곱한 알파로 줄여서 가장자리에 검은 테두리가 생기지 않는다.
        img = src.resize((w, h), Image.Resampling.LANCZOS)
        base = OUT / f'{name}-{VERSION}-{w}'
        img.save(base.with_suffix('.webp'), 'WEBP', quality=WEBP_QUALITY, method=6)
        img.save(base.with_suffix('.png'), 'PNG', optimize=True)
        files += [base.with_suffix('.webp'), base.with_suffix('.png')]
    return files


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    for name in NAMES:
        for f in export(name):
            with Image.open(f) as im:
                print(f'{f.relative_to(ROOT).as_posix()}\t{im.width}x{im.height}\t{f.stat().st_size:,} B')


if __name__ == '__main__':
    main()
