# -*- coding: utf-8 -*-
import copy
from docx import Document
from docx.oxml.ns import qn

PATH = r'C:\Users\w2665\Desktop\毕设\202316510133-吕文熙-基于SpringCloud-的潮牌电商推荐系统的设计与实现-开题报告_12篇.docx'
PATH = r'C:\Users\w2665\Desktop\毕设\202316510133-吕文熙-基于SpringCloud的潮牌电商推荐系统的设计与实现-开题报告_12篇.docx'
doc = Document(PATH)
cell = doc.tables[0].rows[5].cells[0]
p20 = cell.paragraphs[20]

target = None
for r in p20.runs:
    if r.text == '有效提升系统响应速度；':
        target = r
        break
assert target is not None, '未找到目标run'

# 把该run改成"速度"，其后依次插入 [11] 与 "；"
target.text = '有效提升系统响应速度'

sup = None
for r in p20.runs:
    if r.text == '[11]':
        sup = r
        break
assert sup is not None

semi = copy.deepcopy(target._element)
sup_el = sup._element
# 顺序：速度run -> [11] -> ；
semi_el = copy.deepcopy(target._element)
for t in semi_el.findall(qn('w:t')):
    semi_el.remove(t)
newt = semi_el.makeelement(qn('w:t'), {})
newt.text = '；'
newt.set(qn('xml:space'), 'preserve')
semi_el.append(newt)
sup_el.addnext(semi_el)

doc.save(PATH)
d2 = Document(PATH)
t = d2.tables[0].rows[5].cells[0].paragraphs[20].text
i = t.find('[11]')
print('修正后:', repr(t[max(0,i-30):i+35]))
