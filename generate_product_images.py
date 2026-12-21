"""
为潮牌商品生成本地占位图（不依赖外网）。

背景：原 init.sql 使用 picsum.photos 随机图片，导致：
1) 断网/内网答辩环境下图片全部加载失败（本项目截图已验证）；
2) 即使能加载，返回的也是桥梁、风景等随机照片，与"潮牌服饰"毫无关系，
   严重影响演示可信度。

本脚本按商品风格生成带品牌感的设计图：
- 深色底 + 该风格的代表色渐变；
- 中央放置商品名的首字/关键字符作为视觉主体；
- 底部标注风格与品类；
- 叠加网格与噪点，贴合前端"暗黑街头 + 酸性荧光"设计语言。

输出到 frontend/public/img/{id}.png，并在控制台输出可执行的 SQL UPDATE 语句。
"""
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

W = H = 800
OUT = Path(__file__).parent / "frontend" / "public" / "img"
OUT.mkdir(parents=True, exist_ok=True)

# 风格 → (主色, 辅色)
# 注意：主色用于左下标签块（需高饱和、与深色对比强）；
#      背景光晕另行用较暗的 tone，避免整幅画面被主色"糊"成浑浊色。
STYLE_COLORS = {
    "国潮":   ((204, 255, 0),  (26, 40, 8)),
    "街头":   ((255, 45, 111), (44, 12, 26)),
    "机能":   ((0, 229, 255),  (8, 34, 48)),
    "日系":   ((232, 220, 198), (38, 34, 30)),
    "复古":   ((232, 158, 74),  (44, 28, 16)),
    "未来感": ((177, 74, 255),  (30, 12, 48)),
    "极简":   ((238, 238, 242), (30, 30, 34)),
}

INK = (14, 14, 18)

# 商品数据：(id, 名称, 风格, 品类)
PRODUCTS = [
    (1,  "龙鳞刺绣卫衣",     "国潮",   "上衣"),
    (2,  "山水泼墨T恤",      "国潮",   "上衣"),
    (3,  "涂鸦字母连帽卫衣", "街头",   "上衣"),
    (4,  "破洞直筒牛仔裤",   "街头",   "裤装"),
    (5,  "机能工装冲锋衣",   "机能",   "上衣"),
    (6,  "机能束脚工装裤",   "机能",   "裤装"),
    (7,  "日系棉麻衬衫",     "日系",   "上衣"),
    (8,  "日系水洗阔腿裤",   "日系",   "裤装"),
    (9,  "复古学院风针织开衫", "复古", "上衣"),
    (10, "复古高腰直筒裤",   "复古",   "裤装"),
    (11, "像素印花短袖",     "未来感", "上衣"),
    (12, "反光机能马甲",     "未来感", "配饰"),
    (13, "山海经神兽印花T恤", "国潮",  "上衣"),
    (14, "祥云刺绣棒球帽",   "国潮",   "配饰"),
    (15, "极简纯色重磅T恤",  "极简",   "上衣"),
    (16, "极简宽松西裤",     "极简",   "裤装"),
    (17, "国潮盘扣衬衫",     "国潮",   "上衣"),
    (18, "街头印花短裤",     "街头",   "裤装"),
    (19, "机能腰包",         "机能",   "配饰"),
    (20, "日系渔夫帽",       "日系",   "配饰"),
    (21, "复古灯芯绒衬衫",   "复古",   "上衣"),
    (22, "未来感银色夹克",   "未来感", "上衣"),
    (23, "国潮帆布鞋",       "国潮",   "鞋履"),
    (24, "极简小白鞋",       "极简",   "鞋履"),
]


def load_font(size):
    """尽量找一个可显示中文的字体，找不到则退回默认字体。"""
    candidates = [
        r"C:\Windows\Fonts\msyhbd.ttc",
        r"C:\Windows\Fonts\msyh.ttc",
        r"C:\Windows\Fonts\simhei.ttf",
        r"C:\Windows\Fonts\arialbd.ttf",
    ]
    for c in candidates:
        try:
            return ImageFont.truetype(c, size)
        except Exception:
            continue
    return ImageFont.load_default()


def gradient(size, c1, c2, angle=135):
    """生成线性渐变色块。"""
    w, h = size
    base = Image.new("RGB", (w, h))
    px = base.load()
    rad = math.radians(angle)
    dx, dy = math.cos(rad), math.sin(rad)
    denom = abs(dx) * w + abs(dy) * h or 1
    for y in range(h):
        for x in range(0, w, 2):  # 步长2提升速度，后续缩放平滑
            t = ((x * dx + y * dy) + (w if dx < 0 else 0) + (h if dy < 0 else 0)) / denom
            t = min(1.0, max(0.0, t))
            col = tuple(int(c1[i] + (c2[i] - c1[i]) * t) for i in range(3))
            px[x, y] = col
            if x + 1 < w:
                px[x + 1, y] = col
    return base.resize((w, h), Image.BILINEAR)


def make_image(pid, name, style, category):
    c1, c2 = STYLE_COLORS.get(style, ((200, 200, 200), (120, 120, 120)))

    # --- 底色：深色打底 + 风格色径向光晕（用暗色调，避免浑浊） ---
    img = Image.new("RGB", (W, H), INK)
    glow = Image.new("RGB", (W, H), INK)
    gd = ImageDraw.Draw(glow)
    gd.ellipse([W * 0.12, H * 0.05, W * 1.02, H * 0.92], fill=c2)
    glow = glow.filter(ImageFilter.GaussianBlur(150))
    img = Image.blend(img, glow, 0.85)

    # --- 斜向色带：用主色的暗化版本，增强层次但不抢主体 ---
    dark_main = tuple(int(v * 0.16) for v in c1)
    band = gradient((W, H), dark_main, INK, angle=60)
    mask = Image.new("L", (W, H), 0)
    md = ImageDraw.Draw(mask)
    md.polygon([(0, H * 0.62), (W, H * 0.34), (W, H * 0.60), (0, H * 0.90)], fill=120)
    img = Image.composite(band, img, mask)

    # --- 左上角主色光斑：点出该风格的标志色 ---
    spot = Image.new("RGB", (W, H), INK)
    sd = ImageDraw.Draw(spot)
    sd.ellipse([-W * 0.25, -H * 0.22, W * 0.42, H * 0.34], fill=c1)
    spot = spot.filter(ImageFilter.GaussianBlur(120))
    img = Image.blend(img, spot, 0.22)

    draw = ImageDraw.Draw(img, "RGBA")

    # --- 网格肌理 ---
    for x in range(0, W, 50):
        draw.line([(x, 0), (x, H)], fill=(255, 255, 255, 12), width=1)
    for y in range(0, H, 50):
        draw.line([(0, y), (W, y)], fill=(255, 255, 255, 12), width=1)

    # --- 外框 ---
    draw.rectangle([16, 16, W - 16, H - 16], outline=(255, 255, 255, 38), width=2)

    # --- 主体：商品名首个字符 ---
    # 注意：不在图上重复写商品名/风格/品类文字。
    # 卡片本身已经渲染了这些信息，图上再写一遍会与页面文字重复、显得杂乱。
    f_main = load_font(400)
    ch = name[0]
    bbox = draw.textbbox((0, 0), ch, font=f_main)
    tw, th = bbox[2] - bbox[0], bbox[3] - bbox[1]
    tx, ty = (W - tw) / 2 - bbox[0], (H - th) / 2 - bbox[1]
    draw.text((tx + 8, ty + 8), ch, font=f_main, fill=(0, 0, 0, 120))
    draw.text((tx, ty), ch, font=f_main, fill=(255, 255, 255, 232))

    # --- 顶部：仅保留品牌标识，作为图片的统一水印 ---
    f_brand = load_font(32)
    draw.text((44, 42), "TIDE", font=f_brand, fill=(255, 255, 255, 130))
    rb = draw.textbbox((44, 42), "TIDE", font=f_brand)
    draw.text((rb[2] + 4, 42), "®", font=load_font(17), fill=(255, 255, 255, 95))

    # --- 右下角：编号，保留"系列感" ---
    f_no = load_font(22)
    no = f"NO.{pid:03d}"
    nb = draw.textbbox((0, 0), no, font=f_no)
    draw.text((W - 44 - (nb[2] - nb[0]), H - 46), no, font=f_no,
              fill=(255, 255, 255, 80))

    # --- 噪点 ---
    random.seed(pid)
    noise = Image.new("RGB", (W, H))
    npx = noise.load()
    for y in range(0, H, 3):
        for x in range(0, W, 3):
            v = random.randint(0, 255)
            for dy in range(3):
                for dx in range(3):
                    if x + dx < W and y + dy < H:
                        npx[x + dx, y + dy] = (v, v, v)
    img = Image.blend(img, noise, 0.035)

    out = OUT / f"{pid}.png"
    img.save(out, "PNG", optimize=True)
    return out


def main():
    lines = ["-- 商品图片切换为本地资源（离线可用，且与商品风格匹配）", "USE tide_mall;"]
    for pid, name, style, cat in PRODUCTS:
        p = make_image(pid, name, style, cat)
        lines.append(
            f"UPDATE t_product SET image = '/img/{pid}.png' WHERE id = {pid};  -- {name}"
        )
    sql = "\n".join(lines) + "\n"
    (Path(__file__).parent / "sql" / "update_images.sql").write_text(sql, encoding="utf-8")
    print(f"已生成 {len(PRODUCTS)} 张商品图 -> {OUT}")
    print("已写出 SQL -> sql/update_images.sql")


if __name__ == "__main__":
    main()