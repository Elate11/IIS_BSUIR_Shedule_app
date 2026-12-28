#!/usr/bin/env python3
"""
Вырезает фон с фото (или первого кадра видео) и сохраняет два слоя
для 3D-параллакса (iOS Depth Effect) в IIS BSUIR Schedule:
  - <name>_bg.png  — фоновый слой (с опциональным мягким размытием)
  - <name>_fg.png  — передний план с прозрачным фоном (альфа-канал)

Установка:
  pip install rembg[cpu] pillow
  # или с GPU: pip install rembg[gpu] pillow

Примеры:
  python3 tools/remove_bg_3d.py wallpaper.jpg
  python3 tools/remove_bg_3d.py wallpaper.jpg --model birefnet-portrait --bg-blur 8
  python3 tools/remove_bg_3d.py wallpaper.jpg --model bria-rmbg --out-dir ./layers
"""

import argparse
from pathlib import Path
from PIL import Image, ImageFilter
from rembg import new_session, remove


def main() -> None:
    parser = argparse.ArgumentParser(description="Cut out foreground for 3D parallax wallpaper")
    parser.add_argument("input", type=Path, help="Input image path (jpg/png/webp)")
    parser.add_argument(
        "--model",
        default="birefnet-general",
        help="rembg model: birefnet-general (MIT), birefnet-portrait (MIT), bria-rmbg, u2net, silueta",
    )
    parser.add_argument("--bg-blur", type=float, default=6.0, help="Gaussian blur radius for background layer")
    parser.add_argument("--out-dir", type=Path, default=None, help="Output directory (defaults to input dir)")
    args = parser.parse_args()

    src_path: Path = args.input.resolve()
    if not src_path.exists():
        raise FileNotFoundError(f"Input file not found: {src_path}")

    out_dir: Path = (args.out_dir or src_path.parent).resolve()
    out_dir.mkdir(parents=True, exist_ok=True)
    stem = src_path.stem

    print(f"[1/3] Loading image: {src_path}")
    img = Image.open(src_path).convert("RGBA")

    print(f"[2/3] Removing background with model '{args.model}'...")
    session = new_session(args.model)
    fg = remove(img, session=session)

    bg = img.convert("RGB")
    if args.bg_blur > 0:
        bg = bg.filter(ImageFilter.GaussianBlur(radius=args.bg_blur))

    bg_path = out_dir / f"{stem}_bg.png"
    fg_path = out_dir / f"{stem}_fg.png"

    print(f"[3/3] Saving layers:\n  BG -> {bg_path}\n  FG -> {fg_path}")
    bg.save(bg_path, format="PNG")
    fg.save(fg_path, format="PNG")

    print(
        "\nГотово! В приложении:\n"
        "  1. Кастомизация -> Пользовательский фон -> Фото -> выбери *_bg.png\n"
        "  2. Включи 'Эффект 3D (параллакс)' и выбери *_fg.png как передний план.\n"
        "  3. При включённом снегопаде снежинки будут пролетать МЕЖДУ слоями!"
    )


if __name__ == "__main__":
    main()
