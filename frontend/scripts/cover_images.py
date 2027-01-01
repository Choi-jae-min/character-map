"""기본 표지 실루엣 만들기: 크림색 바탕 PNG → 투명 바탕 640px WebP.

쓰는 법: python frontend/scripts/cover_images.py <실루엣 PNG 폴더>
원본(쨈이 만든 실루엣 14장, 81~87·91~97.png)은 배포하지 않는다. 밝은 바탕은 투명해지고 어두운 그림만 남는다.
"""
import sys
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "public" / "covers"
SIZE = 640


def main(src: Path) -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    for i, n in enumerate([*range(81, 88), *range(91, 98)], start=1):
        gray = Image.open(src / f"{n}.png").convert("L")
        # 원본 시트에서 잘라 낼 때 맨 위에 남은 점을 지운다
        gray.paste(255, (0, 0, gray.width, 9))
        big = gray.resize((SIZE, SIZE), Image.LANCZOS)
        alpha = big.point(lambda v: max(0, min(255, (150 - v) * 255 // 60)))
        art = Image.new("RGBA", big.size, (20, 12, 18, 0))
        art.putalpha(alpha)
        art.save(OUT / f"s{i:02d}-v1.webp", quality=82, method=6)


if __name__ == "__main__":
    main(Path(sys.argv[1]))
