# -*- coding: utf-8 -*-
import copy
from docx import Document
from docx.oxml.ns import qn

SRC = r'C:\Users\w2665\Desktop\毕设\202316510133-吕文熙-基于SpringCloud的潮牌电商推荐系统的设计与实现-开题报告.docx'
doc = Document(SRC)
cell = doc.tables[0].rows[5].cells[0]
paras = cell.paragraphs

def set_run_text(run_el, text):
    for t in run_el.findall(qn('w:t')):
        run_el.remove(t)
    t = run_el.makeelement(qn('w:t'), {})
    t.text = text
    t.set(qn('xml:space'), 'preserve')
    run_el.append(t)

# 1) 取 [10] 上标 run 作为模板
p19 = paras[19]
sup_template = None
for r in p19.runs:
    if r.text == '[10]':
        sup_template = copy.deepcopy(r._element)
        break
assert sup_template is not None, '未找到上标模板'

# 2) 段落20：在 run14（'有效提升系统响应速度；'）后插入 [11]
p20 = paras[20]
r14 = None
for r in p20.runs:
    if '有效提升系统响应速度' in r.text:
        r14 = r
        break
assert r14 is not None
new11 = copy.deepcopy(sup_template)
set_run_text(new11, '[11]')
r14._element.addnext(new11)

# 3) 段落21：段末句号前插入 [12]
p21 = paras[21]
last = p21.runs[-1]
txt = last.text
if txt.endswith('。'):
    last.text = txt[:-1]
    new12 = copy.deepcopy(sup_template)
    set_run_text(new12, '[12]')
    last._element.addnext(new12)
    # 句号run（复制正文run的格式）
    dot_el = copy.deepcopy(last._element)
    set_run_text(dot_el, '。')
    new12.addnext(dot_el)
else:
    new12 = copy.deepcopy(sup_template)
    set_run_text(new12, '[12]')
    last._element.addnext(new12)

# 4) 参考文献：复制 [10] 段落格式，追加 [11][12]
paras = cell.paragraphs
ref10_p = None
for p in paras:
    if p.text.startswith('[10]'):
        ref10_p = p
        break
assert ref10_p is not None

refs = [
    '[11]代丹.云原生架构下微服务性能优化实践[J].网络安全和信息化,2025(6):65-66.',
    '[12]黄欢,王礼洋,杨恒.基于Dubbo微服务架构的汽车电商平台设计与实现[J].现代信息科技,2026,10(13):102-106.',
]
prev = ref10_p._p
for text in refs:
    newp = copy.deepcopy(ref10_p._p)
    # 保留第一个run，删掉其余run
    runs = newp.findall(qn('w:r'))
    for extra in runs[1:]:
        newp.remove(extra)
    if runs:
        set_run_text(runs[0], text)
    prev.addnext(newp)
    prev = newp

out = SRC
try:
    doc.save(out)
    print('已保存原文件:', out)
except Exception as e:
    out = SRC.replace('.docx', '_12篇.docx')
    doc.save(out)
    print('原文件占用，另存为:', out, '|', e)

# 验证
doc2 = Document(out)
c2 = doc2.tables[0].rows[5].cells[0]
import re
print('\n=== 正文引用顺序 ===')
order = []
for i, p in enumerate(c2.paragraphs):
    if p.text.strip().startswith('六、主要参考文献'):
        break
    for r in p.runs:
        for m in re.findall(r'\[\d+\]', r.text):
            order.append(m)
print(order)

print('\n=== 参考文献列表 ===')
n = 0
for p in c2.paragraphs:
    if re.match(r'^\[\d+\]', p.text.strip()):
        n += 1
        print(p.text.strip()[:110])
print('总条数:', n)
