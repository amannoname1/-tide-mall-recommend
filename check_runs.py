#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""检查run结构"""
from docx import Document
doc = Document(r'C:\Users\w2665\Desktop\毕设\开题报告\基于SpringCloud的潮牌电商推荐系统的设计与实现-开题报告.docx')
cell = doc.tables[0].rows[5].cells[0]
for idx in [1, 9, 11, 12, 20, 21]:
    p = cell.paragraphs[idx]
    print(f'=== 段落{idx} runs ===')
    for j, r in enumerate(p.runs):
        sup = 'SUP' if r.font.superscript else ''
        print(f'  run{j} [{sup}]: "{r.text[-70:]}"')
    print()
