#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""按正文出现顺序重新编号文献引用，只改文字不改格式"""
import re
from docx import Document

doc = Document(r'C:\Users\w2665\Desktop\毕设\开题报告\基于SpringCloud的潮牌电商推荐系统的设计与实现-开题报告.docx')
cell = doc.tables[0].rows[5].cells[0]

# 旧编号 -> 新编号映射（按正文首次出现顺序）
# 出现顺序: 段落1[4]=罗璐, [1]=黄思齐, [2]=赵春辉; 段8[3]=陈洋广,[9]=Sohn;
#           段9[8]=Reddy,[10]=Fauziah; 段12[5]=田保军,[6]=张俊杰; 段20[7]=张艳菊
mapping = {
    '1': '2',   # 黄思齐
    '2': '3',   # 赵春辉
    '3': '4',   # 陈洋广
    '4': '1',   # 罗璐
    '5': '8',   # 田保军
    '6': '9',   # 张俊杰
    '7': '10',  # 张艳菊
    '8': '6',   # Reddy
    '9': '5',   # Sohn
    '10': '7',  # Fauziah
}

def remap_citations(text):
    """把文本中的 [n] 替换为新编号"""
    def replace_match(m):
        old = m.group(1)
        new = mapping.get(old, old)
        return f'[{new}]'
    return re.sub(r'\[(\d+)\]', replace_match, text)

# ===== 修改正文引用（只改run的text，不动格式）=====
# 含引用的段落索引
cite_paras = [1, 8, 9, 11, 12, 20, 21]
for idx in cite_paras:
    p = cell.paragraphs[idx]
    for run in p.runs:
        if '[' in run.text and ']' in run.text:
            old_text = run.text
            new_text = remap_citations(old_text)
            if old_text != new_text:
                run.text = new_text
                print(f'  段落{idx}: "{old_text}" -> "{new_text}"')

# ===== 重新排序参考文献列表 =====
# 先找到参考文献段落范围（从"六、主要参考文献"之后开始）
ref_start = None
for i, p in enumerate(cell.paragraphs):
    if '主要参考文献' in p.text:
        ref_start = i + 1
        break

print(f'\n参考文献从段落{ref_start}开始')

# 收集所有参考文献条目
refs = {}
ref_paras = []
for i in range(ref_start, len(cell.paragraphs)):
    p = cell.paragraphs[i]
    t = p.text.strip()
    if t.startswith('[') and ']' in t[:6]:
        # 提取旧编号
        m = re.match(r'\[(\d+)\]', t)
        if m:
            old_num = m.group(1)
            refs[old_num] = t
            ref_paras.append(i)
            print(f'  收集到旧[{old_num}]: {t[:60]}...')

print(f'\n共收集 {len(refs)} 条参考文献')

# 按新顺序生成参考文献文本（去重，保留第一个出现的版本）
new_refs = {}
for old_num, text in refs.items():
    new_num = mapping.get(old_num, old_num)
    if new_num not in new_refs:  # 去重
        # 替换编号
        new_text = re.sub(r'^\[\d+\]', f'[{new_num}]', text)
        new_refs[new_num] = new_text

# 按新编号排序
sorted_refs = sorted(new_refs.items(), key=lambda x: int(x[0]))
print(f'\n去重后共 {len(sorted_refs)} 条')
for num, text in sorted_refs:
    print(f'  新[{num}]: {text[:80]}...')

# 写回参考文献段落：先清空所有ref段落，再按顺序写入
# 由于段落数可能变化，我们用前10个ref段落位置写入
for i, para_idx in enumerate(ref_paras[:10]):
    p = cell.paragraphs[para_idx]
    if i < len(sorted_refs):
        # 保留第一个run的格式
        if p.runs:
            first_run = p.runs[0]
            # 清空所有run
            for r in p.runs:
                r.text = ''
            # 写入新文本
            first_run.text = sorted_refs[i][1]
        else:
            p.text = sorted_refs[i][1]
    else:
        # 多余的段落清空
        for r in p.runs:
            r.text = ''

# 如果还有多余的ref段落（比如重复的），清空它们
for para_idx in ref_paras[10:]:
    p = cell.paragraphs[para_idx]
    for r in p.runs:
        r.text = ''

# 保存
output = r'C:\Users\w2665\Desktop\毕设\开题报告\基于SpringCloud的潮牌电商推荐系统的设计与实现-开题报告.docx'
doc.save(output)
print(f'\n已保存: {output}')

# 验证
doc2 = Document(output)
cell2 = doc2.tables[0].rows[5].cells[0]
print('\n=== 验证：正文引用出现顺序 ===')
for i, p in enumerate(cell2.paragraphs):
    for r in p.runs:
        if '[' in r.text and ']' in r.text:
            cites = re.findall(r'\[\d+\]', r.text)
            if cites:
                print(f'  段落{i}: {cites}')
