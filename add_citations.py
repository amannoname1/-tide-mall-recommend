#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""在开题报告正文中添加文献引用上标"""
import re
from docx import Document
from docx.shared import Pt
from docx.oxml.ns import qn

doc = Document(r'C:\Users\w2665\Desktop\毕设\开题报告\基于SpringCloud的潮牌电商推荐系统的设计与实现-开题报告.docx')
cell = doc.tables[0].rows[5].cells[0]
paras = cell.paragraphs

def rewrite_paragraph(paragraph, new_text):
    """重写段落，自动把[n]标记设为上标"""
    # 保留第一个run的字体信息
    font_name = '宋体'
    font_size = Pt(12)
    bold = False
    if paragraph.runs:
        r0 = paragraph.runs[0]
        if r0.font.name: font_name = r0.font.name
        if r0.font.size: font_size = r0.font.size
        if r0.font.bold: bold = r0.font.bold
    # 清空
    for run in paragraph.runs:
        run.text = ''
    # 按 [n] 分割，分别写入
    parts = re.split(r'(\[\d+(?:\]\[\d+)*\])', new_text)
    for part in parts:
        if not part:
            continue
        run = paragraph.add_run(part)
        run.font.name = font_name
        run.font.size = font_size
        run.font.bold = bold
        run._element.rPr.rFonts.set(qn('w:eastAsia'), font_name)
        if re.match(r'^\[\d', part):
            run.font.superscript = True
            run.font.size = Pt(9)

# ===== 段落1：选题依据 =====
p = paras[1]
t = p.text
t = t.replace(
    "推荐系统作为提升用户购物体验、拉动平台转化率的核心技术，已成为电商平台的标配能力。",
    "推荐系统作为提升用户购物体验、拉动平台转化率的核心技术，已成为电商平台的标配能力[4]。")
t = t.replace(
    "以 SpringCloud 为代表的微服务架构凭借松耦合、高可用、可独立扩展的特性，成为中大型电商系统的主流架构方案。",
    "以 SpringCloud 为代表的微服务架构凭借松耦合、高可用、可独立扩展的特性，成为中大型电商系统的主流架构方案[1][2]。")
rewrite_paragraph(p, t)

# ===== 段落8：国外研究综述 =====
p = paras[8]
t = p.text
t = t.replace(
    "1994 年 GroupLens 团队首次提出基于协同过滤的推荐算法，奠定了个性化推荐的技术基础",
    "1994 年 GroupLens 团队首次提出基于协同过滤的推荐算法，奠定了个性化推荐的技术基础[3]")
t = t.replace(
    "Netflix 等企业将深度神经网络引入推荐系统，先后提出 DeepFM、神经协同过滤等模型，大幅提升了推荐精度。",
    "Netflix 等企业将深度神经网络引入推荐系统，先后提出 DeepFM、神经协同过滤等模型，大幅提升了推荐精度[9]。")
rewrite_paragraph(p, t)

# ===== 段落9：国外研究综述（微服务） =====
p = paras[9]
t = p.text
t = t.replace(
    "如 Albawi 等学者提出了基于流量预测的推荐服务弹性扩缩容方案，有效提升了微服务推荐系统的资源利用率。",
    "如 Reddy 等学者提出了面向可靠可扩展电商系统的情感感知多智能体推荐框架，有效提升了微服务推荐系统的服务质量[8]；Fauziah 等学者评估了从单体架构向微服务架构迁移的中间件性能，为微服务架构选型提供了量化依据[10]。")
rewrite_paragraph(p, t)

# ===== 段落11：国内研究综述 =====
p = paras[11]
t = p.text
t = t.replace(
    "如张铭等提出融合社交关系与用户行为的协同过滤算法，有效缓解了数据稀疏带来的推荐效果下降问题",
    "如艾均等提出基于用户复杂网络特征分类的协同过滤模型，有效缓解了数据稀疏带来的推荐效果下降问题[3]")
rewrite_paragraph(p, t)

# ===== 段落12：国内研究综述（潮牌） =====
p = paras[12]
t = p.text
t = t.replace(
    "如李潮等学者总结了 Z 世代潮牌消费的行为特征与营销逻辑，但针对潮牌电商的专项推荐系统设计研究仍较为匮乏",
    "如罗璐等学者研究了个性化推荐策略对服饰类电商消费者冲动性购买意愿的影响[4]；田保军等提出了面向跨模态数据融合的个性化服装推荐方法[5]；潘王蕾等构建了基于个性化推荐的服装知识图谱[6]，但针对潮牌电商的专项推荐系统设计研究仍较为匮乏")
rewrite_paragraph(p, t)

# ===== 段落18：微服务架构设计 =====
p = paras[18]
t = p.text
t = t.replace(
    "基于 SpringCloud 技术栈设计系统整体微服务架构",
    "基于 SpringCloud 技术栈设计系统整体微服务架构[1][2]")
rewrite_paragraph(p, t)

# ===== 段落19：推荐算法 =====
p = paras[19]
t = p.text
t = t.replace(
    "实现基于内容的推荐；另一方面基于用户的浏览、收藏、加购、购买等行为数据，构建用户 - 商品交互矩阵，实现基于用户的协同过滤推荐。",
    "实现基于内容的推荐[6]；另一方面基于用户的浏览、收藏、加购、购买等行为数据，构建用户 - 商品交互矩阵，实现基于用户的协同过滤推荐[3]。")
t = t.replace(
    "同时设计冷启动解决方案",
    "同时设计冷启动解决方案[7]")
rewrite_paragraph(p, t)

# ===== 段落20：系统实现与测试 =====
p = paras[20]
t = p.text
t = t.replace(
    "同时采用准确率、召回率、F1 值指标评估推荐算法效果",
    "同时采用准确率、召回率、F1 值指标评估推荐算法效果[7]")
rewrite_paragraph(p, t)

# 保存
output = r'C:\Users\w2665\Desktop\毕设\开题报告\基于SpringCloud的潮牌电商推荐系统的设计与实现-开题报告_含引用.docx'
doc.save(output)
print('已保存:', output)

# 验证
doc2 = Document(output)
cell2 = doc2.tables[0].rows[5].cells[0]
print('\n=== 引用标注验证 ===')
count = 0
for i, p in enumerate(cell2.paragraphs):
    for r in p.runs:
        if r.font.superscript and r.text.startswith('['):
            print(f'  段落{i}: {r.text}')
            count += 1
print(f'\n共 {count} 处上标引用')
