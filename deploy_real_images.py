# -*- coding: utf-8 -*-
"""
把真实商品照片部署到 TIDE 商城，并同步更新数据库中的商品名。

数据来源（均为公开的真实商品图）：
  - DummyJSON  https://dummyjson.com   （mens-shirts / mens-shoes / womens-bags / sunglasses）
  - FakeStoreAPI https://fakestoreapi.com （clothing 类目）

做法：
  1. 下载每个商品的 1000x1000 主图
  2. 统一裁切为 800x800、居中、加暗色底（避免白底突兀）
  3. 保存为 frontend/public/img/{id}.png
  4. 输出 SQL 用于更新商品名称，使其与图片内容严格对应
"""

import io
import json
import os
import urllib.request
from PIL import Image

ROOT = os.path.dirname(os.path.abspath(__file__))
IMG_DIR = os.path.join(ROOT, "frontend", "public", "img")
CACHE = os.path.join(ROOT, ".shots", "real_cache")
SIZE = 800
UA = {"User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64)"}

# ---------------------------------------------------------------
# 商品映射：id -> (新名称, 风格, 品类, 副标题, 图片URL)
# 名称与图片内容严格一致
# ---------------------------------------------------------------
DJ = "https://cdn.dummyjson.com/product-images"
FS = "https://fakestoreapi.com/img"

PRODUCTS = [
    # ---- 格纹 / 印花衬衫 (DJ83,85,86,87) ----
    (1, "复古红黑格纹衬衫", "复古", "上衣", "法兰绒面料 / 宽松版型",
     f"{DJ}/mens-shirts/man-plaid-shirt/1.webp"),
    (2, "经典蓝黑格纹衬衫", "国潮", "上衣", "免烫抗皱 / 商务休闲",
     f"{DJ}/mens-shirts/blue-&-black-check-shirt/1.webp"),
    (3, "日系蓝绿格纹衬衫", "日系", "上衣", "纯棉磨毛 / 落肩剪裁",
     f"{DJ}/mens-shirts/men-check-shirt/1.webp"),
    (4, "日系碎花短袖衬衫", "日系", "上衣", "热带印花 / 古巴领",
     f"{DJ}/mens-shirts/man-short-sleeve-shirt/1.webp"),

    # ---- T恤 (DJ84, FS18,19,2,20) ----
    (5, "极简纯白V领T恤", "极简", "上衣", "精梳棉 / 修身剪裁",
     f"{FS}/71z3kpMAYsL._AC_UY879_t.png"),
    (6, "街头红色V领T恤", "街头", "上衣", "高饱和染色 / 弹力面料",
     f"{FS}/51eg55uWmdL._AC_UX679_t.png"),
    (7, "机能黑白插肩T恤", "机能", "上衣", "插肩袖 / 速干透气",
     f"{FS}/71-3HjGNDUL._AC_SY879._SX._UX._SY._UY_t.png"),
    (8, "复古字母印花T恤", "复古", "上衣", "水洗做旧 / 宽松落肩",
     f"{FS}/61pHAEJ4NML._AC_UX679_t.png"),
    (9, "极简白色运动T恤", "极简", "上衣", "吸湿排汗 / 运动短袖",
     f"{DJ}/mens-shirts/gigabyte-aorus-men-tshirt/1.webp"),

    # ---- 外套 (FS3, FS15, FS16, FS17) ----
    (10, "机能卡其工装夹克", "机能", "上衣", "多口袋 / 防风立领",
     f"{FS}/71li-ujtlUL._AC_UX679_t.png"),
    (11, "机能紫色冲锋衣", "机能", "上衣", "三合一 / 防风防泼水",
     f"{FS}/51Y5NI-I5jL._AC_UX679_t.png"),
    (12, "街头酷黑连帽外套", "街头", "上衣", "人造皮 / 拉链连帽",
     f"{FS}/81XH0e8fefL._AC_UY879_t.png"),
    (13, "日系藏蓝长风衣", "日系", "上衣", "中长款 / 防风保暖",
     f"{FS}/71HblAHs5xL._AC_UY879_-2t.png"),

    # ---- 鞋 (DJ88,89,90,91,92) ----
    (14, "国潮红黑篮球鞋", "国潮", "鞋履", "高帮 / 复古AJ配色",
     f"{DJ}/mens-shoes/nike-air-jordan-1-red-and-black/1.webp"),
    (15, "复古白绿运动鞋", "复古", "鞋履", "棒球钉鞋 / 经典白绿",
     f"{DJ}/mens-shoes/nike-baseball-cleats/1.webp"),
    (16, "未来感撞色球鞋", "未来感", "鞋履", "黄蓝撞色 / 老爹鞋",
     f"{DJ}/mens-shoes/puma-future-rider-trainers/1.webp"),
    (17, "极简白红休闲鞋", "极简", "鞋履", "低帮板鞋 / 百搭小白鞋",
     f"{DJ}/mens-shoes/sports-sneakers-off-white-&-red/1.webp"),
    (18, "街头白红厚底鞋", "街头", "鞋履", "增高厚底 / 街头风",
     f"{DJ}/mens-shoes/sports-sneakers-off-white-red/1.webp"),

    # ---- 包 (DJ172,173,174,176, FS1) ----
    (19, "机能深蓝手提包", "机能", "配饰", "大容量 / 通勤手提",
     f"{DJ}/womens-bags/blue-women's-handbag/1.webp"),
    (20, "复古棕色真皮包", "复古", "配饰", "头层牛皮 / 复古棕",
     f"{DJ}/womens-bags/heshe-women's-leather-bag/1.webp"),
    (21, "极简黑色方型包", "极简", "配饰", "简约线条 / 硬挺包型",
     f"{DJ}/womens-bags/women-handbag-black/1.webp"),
    (22, "日系白色双肩包", "日系", "配饰", "仿皮材质 / 大容量",
     f"{DJ}/womens-bags/white-faux-leather-backpack/1.webp"),

    # ---- 墨镜 (DJ154,155,157) ----
    (23, "复古黑框墨镜", "复古", "配饰", "经典方框 / UV400",
     f"{DJ}/sunglasses/black-sun-glasses/1.webp"),
    (24, "未来感银白墨镜", "未来感", "配饰", "一体式镜片 / 反射银",
     f"{DJ}/sunglasses/sunglasses/1.webp"),
]


def download(url, cache_path):
    if os.path.exists(cache_path) and os.path.getsize(cache_path) > 1000:
        return cache_path
    req = urllib.request.Request(url, headers=UA)
    with urllib.request.urlopen(req, timeout=30) as r:
        data = r.read()
    os.makedirs(os.path.dirname(cache_path), exist_ok=True)
    with open(cache_path, "wb") as f:
        f.write(data)
    return cache_path


def process(src_path, dst_path):
    """
    统一成 800x800，采用「完整显示 + 居中留白」策略。

    之前的做法是"按短边放大后裁切"，导致竖长图（如衣服）上下被切掉，
    只剩一块布料，看不出是什么商品。
    改为按长边缩放、整图完整放入画布，四周补深色底，
    保证每件商品都能完整呈现。
    """
    im = Image.open(src_path)
    if im.mode in ("RGBA", "LA", "P"):
        im = im.convert("RGBA")
        bg = Image.new("RGBA", im.size, (16, 16, 20, 255))
        bg.alpha_composite(im)
        im = bg
    im = im.convert("RGB")

    W, H = im.size
    scale = SIZE / max(W, H)
    nw, nh = max(1, int(W * scale + 0.5)), max(1, int(H * scale + 0.5))
    im = im.resize((nw, nh), Image.LANCZOS)

    # 取图片四角的中位色作为画布底色，白底图会自然过渡
    px = im.load()
    corners = [px[1, 1], px[nw - 2, 1], px[1, nh - 2], px[nw - 2, nh - 2]]
    r = sorted(c[0] for c in corners)[1]
    g = sorted(c[1] for c in corners)[1]
    b = sorted(c[2] for c in corners)[1]
    # 如果底色接近纯白（常见于电商抠图），统一换成系统深色底，避免和暗色页面割裂
    if r > 235 and g > 235 and b > 235:
        r, g, b = 16, 16, 20

    canvas = Image.new("RGB", (SIZE, SIZE), (r, g, b))
    canvas.paste(im, ((SIZE - nw) // 2, (SIZE - nh) // 2))

    os.makedirs(os.path.dirname(dst_path), exist_ok=True)
    canvas.save(dst_path, "PNG", optimize=True)
    return dst_path


def main():
    os.makedirs(IMG_DIR, exist_ok=True)
    os.makedirs(CACHE, exist_ok=True)
    sql_lines = ["USE tide_mall;", ""]

    ok = fail = 0
    for pid, name, style, cat, sub, url in PRODUCTS:
        cache = os.path.join(CACHE, f"{pid}" + os.path.splitext(url.split("?")[0])[1])
        dst = os.path.join(IMG_DIR, f"{pid}.png")
        try:
            src = download(url, cache)
            process(src, dst)
            size_kb = os.path.getsize(dst) // 1024
            print(f"  [{pid:02d}] {name:14s} OK  {size_kb}KB")
            ok += 1
        except Exception as e:
            print(f"  [{pid:02d}] {name:14s} FAIL {e}")
            fail += 1
            continue

        esc = name.replace("'", "''")
        subesc = sub.replace("'", "''")
        sql_lines.append(
            f"UPDATE t_product SET name='{esc}', style_tag='{style}', "
            f"category='{cat}', subtitle='{subesc}', image='/img/{pid}.png' WHERE id={pid};"
        )

    sql_path = os.path.join(ROOT, "sql", "update_real_images.sql")
    with open(sql_path, "w", encoding="utf-8") as f:
        f.write("\n".join(sql_lines) + "\n")

    print(f"\n成功 {ok} 张，失败 {fail} 张")
    print(f"SQL 已生成: {sql_path}")


if __name__ == "__main__":
    main()