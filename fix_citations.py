#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""拆开连排引用，去掉重复引用，只改文字不动格式"""
import re
from docx import Document
from docx.oxml import OxmlElement
from docx.oxml.ns import qn

doc = Document(r'C:\Users\w2665\Desktop\毕设\开题报告\基于SpringCloud的潮牌电商推荐系统的设计与实现-开题报告.docx')
cell = doc.tables[0].rows[5].cells[0]

def make_sup_run(text):
    """创建上标run元素"""
    new_r = OxmlElement('w:r')
    rPr = OxmlElement('w:rPr')
    vertAlign = OxmlElement('w:vertAlign')
    vertAlign.set(qn('w:val'), 'superscript')
    rPr.append(vertAlign)
    sz = OxmlElement('w:sz')
    sz.set(qn('w:val'), '18')
    rPr.append(sz)
    new_r.append(rPr)
    t = OxmlElement('w:t')
    t.text = text
    t.set(qn('xml:space'), 'preserve')
    new_r.append(t)
    return new_r

def make_text_run(text):
    """创建普通文本run元素"""
    new_r = OxmlElement('w:r')
    rPr = OxmlElement('w:rPr')
    sz = OxmlElement('w:sz')
    sz.set(qn('w:val'), '24')
    rPr.append(sz)
    rFonts = OxmlElement('w:rFonts')
    rFonts.set(qn('w:eastAsia'), '宋体')
    rPr.append(rFonts)
    new_r.append(rPr)
    t = OxmlElement('w:t')
    t.text = text
    t.set(qn('xml:space'), 'preserve')
    new_r.append(t)
    return new_r

# ===== 段落1：把[2][3]拆开 =====
# 原: ...主流架构方案[2][3]。本论文...
# 改: ...主流架构方案[2]，相关研究进一步验证了SpringCloud技术栈在电商平台中的落地效果[3]。本论文...
p = cell.paragraphs[1]
p.runs[3].text = "[2]"  # 上标run从[2][3]改为[2]
# 先插[3]（在run3后面），再插文本（在run3后面，文本会跑到run3和[3]之间）
sup3 = make_sup_run("[3]")
p.runs[3]._element.addnext(sup3)
text_run = make_text_run("，相关研究进一步验证了SpringCloud技术栈在电商平台中的落地效果")
p.runs[3]._element.addnext(text_run)
print("段落1: [2][3]已拆开")

# ===== 段落11：去掉重复的[4] =====
p = cell.paragraphs[11]
for r in p.runs:
    if "[4]" in r.text:
        r.text = r.text.replace("[4]", "")
        print("段落11: 去掉重复[4]")

# ===== 段落12：去掉重复的[1]（罗璐已在段落1引用）=====
p = cell.paragraphs[12]
for r in p.runs:
    if "[1]" in r.text:
        r.text = r.text.replace("[1]", "")
        print("段落12: 去掉重复[1]")

# ===== 段落20：去掉重复的[9]和[4]，保留[10] =====
p = cell.paragraphs[20]
for r in p.runs:
    if "[9]" in r.text:
        r.text = r.text.replace("[9]", "")
        print("段落20: 去掉重复[9]")
    if "[4]" in r.text:
        r.text = r.text.replace("[4]", "")
        print("段落20: 去掉重复[4]")

# ===== 段落21：去掉重复的[10]（已在段落20引用）=====
p = cell.paragraphs[21]
for r in p.runs:
    if "[10]" in r.text:
        r.text = r.text.replace("[10]", "")
        print("段落21: 去掉重复[10]")

# 保存
output = r'C:\Users\w2665\Desktop\毕设\开题报告\基于SpringCloud的潮牌电商推荐系统的设计与实现-开题报告.docx'
doc.save(output)
print(f"\n已保存: {output}")

# 验证
doc2 = Document(output)
cell2 = doc2.tables[0].rows[5].cells[0]
print("\n=== 验证：正文所有引用 ===")
ref_start = None
for i, p in enumerate(cell2.paragraphs):
    if '主要参考文献' in p.text:
        ref_start = i
        break

all_cites = []
for i, p in enumerate(cell2.paragraphs):
    if i >= ref_start:
        break
    for r in p.runs:
        cites = re.findall(r'\[\d+\]', r.text)
        for c in cites:
            all_cites.append((i, c, r.font.superscript))

print(f"共 {len(all_cites)} 处引用:")
for idx, (para, cite, sup) in enumerate(all_cites):
    print(f"  {idx+1}. 段落{para}: {cite} {'(上标)' if sup else '(普通)'}")

# 检查是否有重复
cite_nums = [c for _, c, _ in all_cites]
from collections import Counter
counts = Counter(cite_nums)
dups = {k: v for k, v in counts.items() if v > 1}
if dups:
    print(f"\n⚠️ 重复引用: {dups}")
else:
    print("\n✅ 无重复引用")

# 检查是否有连排
has_consecutive = False
for i, p in enumerate(cell2.paragraphs):
    if i >= ref_start:
        break
    for r in p.runs:
        if re.search(r'\[\d+\]\[\d+\]', r.text):
            print(f"⚠️ 连排引用在段落{i}: {r.text}")
            has_consecutive = True
if not has_consecutive:
    print("✅ 无连排引用")
