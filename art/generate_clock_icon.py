"""生成显示 9 时 49 分 (5 + 5/11) 秒的 SVG 时钟图标。"""

import argparse
from fractions import Fraction
from pathlib import Path


def build_svg() -> str:
    seconds = Fraction(5) + Fraction(5, 11)
    minutes = 49 + seconds / 60
    hours = 9 + minutes / 60

    # 以 12 点为零度，顺时针旋转。先用分数计算，再转换为 SVG 所需的小数。
    hour_angle = hours * 30
    minute_angle = minutes * 6
    second_angle = seconds * 6

    ticks = []
    for hour in range(12):
        major = hour % 3 == 0
        inner_y = 203 if major else 218
        color = "#17233B" if major else "#62718A"
        width = 18 if major else 12
        ticks.append(
            f'    <line x1="512" y1="162" x2="512" y2="{inner_y}" '
            f'stroke="{color}" stroke-width="{width}" '
            f'transform="rotate({hour * 30} 512 512)"/>'
        )
    dial_ticks = "\n".join(ticks)

    return f'''<svg xmlns="http://www.w3.org/2000/svg"
     width="1024" height="1024" viewBox="0 0 1024 1024"
     role="img" aria-labelledby="title">
  <title id="title">9 时 49 分 (5 + 5/11) 秒</title>
  <rect width="1024" height="1024" fill="#FFFFFF"/>
  <circle cx="512" cy="512" r="390" fill="none" stroke="#17233B" stroke-width="30"/>

  <g stroke-linecap="round">
{dial_ticks}
  </g>

  <g stroke-linecap="round">
    <line id="minute-hand" x1="512" y1="512" x2="512" y2="242"
          stroke="#17233B" stroke-width="22"
          transform="rotate({float(minute_angle):.12f} 512 512)"/>
    <line id="hour-hand" x1="512" y1="512" x2="512" y2="345"
          stroke="#17233B" stroke-width="42"
          transform="rotate({float(hour_angle):.12f} 512 512)"/>
    <line id="second-hand" x1="512" y1="561" x2="512" y2="224"
          stroke="#245BE8" stroke-width="13"
          transform="rotate({float(second_angle):.12f} 512 512)"/>
  </g>

  <circle cx="512" cy="512" r="23" fill="#17233B"/>
  <circle cx="512" cy="512" r="9" fill="#245BE8"/>
</svg>
'''


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", nargs="?", type=Path, default=Path("clock-icon.svg"))
    args = parser.parse_args()
    args.output.write_text(build_svg(), encoding="utf-8")
