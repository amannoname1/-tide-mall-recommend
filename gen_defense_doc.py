#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""生成开题答辩演讲稿(精简版)+问答 Word文档"""
from docx import Document
from docx.shared import Pt, Cm, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml.ns import qn

doc = Document()
style = doc.styles['Normal']
style.font.name = '宋体'
style.font.size = Pt(12)
style._element.rPr.rFonts.set(qn('w:eastAsia'), '宋体')

def add_title(text, level=0):
    if level == 0:
        p = doc.add_heading(text, level=0)
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        for run in p.runs:
            run.font.name = '黑体'
            run._element.rPr.rFonts.set(qn('w:eastAsia'), '黑体')
            run.font.size = Pt(22)
            run.font.color.rgb = RGBColor(0, 0, 0)
    else:
        p = doc.add_heading(text, level=level)
        for run in p.runs:
            run.font.name = '黑体'
            run._element.rPr.rFonts.set(qn('w:eastAsia'), '黑体')
            run.font.color.rgb = RGBColor(0, 0, 0)
            run.font.size = Pt(16) if level == 1 else Pt(14)
    return p

def add_para(text, bold=False, indent=True, size=12):
    p = doc.add_paragraph()
    if indent:
        p.paragraph_format.first_line_indent = Cm(0.74)
    p.paragraph_format.line_spacing = 1.5
    p.paragraph_format.space_after = Pt(6)
    run = p.add_run(text)
    run.font.name = '宋体'
    run._element.rPr.rFonts.set(qn('w:eastAsia'), '宋体')
    run.font.size = Pt(size)
    run.bold = bold
    return p

def add_qa(q, a):
    p = doc.add_paragraph()
    p.paragraph_format.line_spacing = 1.5
    p.paragraph_format.space_after = Pt(4)
    run = p.add_run('Q：' + q)
    run.font.name = '黑体'
    run._element.rPr.rFonts.set(qn('w:eastAsia'), '黑体')
    run.font.size = Pt(12)
    run.bold = True
    p2 = doc.add_paragraph()
    p2.paragraph_format.first_line_indent = Cm(0.74)
    p2.paragraph_format.line_spacing = 1.5
    p2.paragraph_format.space_after = Pt(10)
    run2 = p2.add_run('A：' + a)
    run2.font.name = '宋体'
    run2._element.rPr.rFonts.set(qn('w:eastAsia'), '宋体')
    run2.font.size = Pt(12)

# ========== 封面 ==========
doc.add_paragraph()
doc.add_paragraph()
add_title('基于SpringCloud的潮牌电商推荐系统')
add_title('的设计与实现')
doc.add_paragraph()
p = doc.add_paragraph()
p.alignment = WD_ALIGN_PARAGRAPH.CENTER
run = p.add_run('——开题答辩演讲稿与答辩问答')
run.font.name = '楷体'
run._element.rPr.rFonts.set(qn('w:eastAsia'), '楷体')
run.font.size = Pt(16)
doc.add_paragraph()
doc.add_paragraph()
for line in ['学    院：计算机学院', '专    业：计算机科学与技术', '答辩人：XXX', '指导教师：XXX', '答辩日期：2026年X月X日']:
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = p.add_run(line)
    run.font.name = '宋体'
    run._element.rPr.rFonts.set(qn('w:eastAsia'), '宋体')
    run.font.size = Pt(14)

doc.add_page_break()

# ========== 演讲稿（精简版，约5分钟） ==========
add_title('第一部分  开题答辩演讲稿', level=1)

add_para('尊敬的各位老师，大家好！我是XXX，我的毕设题目是《基于SpringCloud的潮牌电商推荐系统的设计与实现》。下面从五个方面进行汇报。', bold=True, indent=False)

add_title('一、研究背景与意义', level=2)
add_para('随着Z世代成为消费主力，潮牌服饰市场快速增长，但传统电商存在信息过载问题，用户难以快速找到符合自身风格的商品。同时，单体架构在高并发下扩展性差。本课题将微服务架构与混合推荐算法结合，面向潮牌场景构建电商推荐系统，既具有技术实践价值，也能提升用户购物体验。')

add_title('二、研究现状', level=2)
add_para('架构方面，耿晓利等研究了高并发分布式电商架构，赵春辉实现了基于Spring Cloud的电商平台；算法方面，艾均等提出基于用户复杂网络的协同过滤模型，Sohn等提出多模态深度学习时尚推荐方法。现有研究将微服务与推荐算法深度结合、面向潮牌细分领域的完整系统仍较少，这正是本课题的切入点。')

add_title('三、研究内容与系统设计', level=2)
add_para('系统采用四层微服务架构：接入层（Vue3前端）、网关层（Spring Cloud Gateway，负责路由和JWT鉴权）、服务层（用户、商品、订单、推荐四个微服务，Nacos注册中心）、数据层（MySQL）。')
add_para('核心功能包括：用户注册登录与余额管理、商品浏览与沉浸式预览、购物车与沙箱支付、个性化推荐。数据库设计8张核心表，其中用户行为表记录浏览/收藏/购买数据，为推荐算法提供支撑。')

add_title('四、关键技术与创新点', level=2)
add_para('关键技术：第一，SpringCloud微服务技术栈，含Nacos、Gateway、OpenFeign；第二，混合推荐算法，内容推荐（风格标签相似度）权重0.6加协同过滤（用户行为Jaccard相似度）权重0.4，冷启动用热门兜底；第三，JWT无状态鉴权；第四，下单事务保证数据一致性。')
add_para('创新点：一是面向潮牌场景的风格化混合推荐，二是推荐结果附带可解释理由，三是沉浸式商品预览弹窗交互，四是沙箱模拟支付完整闭环。')

add_title('五、进度安排与预期成果', level=2)
add_para('进度按九个阶段推进：目前已完成选题与需求分析，接下来完成开题、系统设计、后端开发、推荐算法与支付、前端联调、测试、论文撰写与答辩。预期成果为一套完整可运行的潮牌电商推荐系统（含前后端和数据库）、毕业论文及配套文档。')

add_para('以上就是我的汇报，请各位老师批评指正，谢谢！', bold=True, indent=False)

doc.add_page_break()

# ========== 答辩问答 ==========
add_title('第二部分  答辩问答参考', level=1)
add_para('以下整理了15个典型问题及参考回答。', indent=False)

add_title('一、技术选型类', level=2)
add_qa('为什么选择SpringCloud微服务架构，而不是单体架构或Dubbo？',
    'SpringCloud生态完整，Nacos、Gateway、OpenFeign等组件成熟，与Spring Boot无缝集成，适合快速落地。相比Dubbo，SpringCloud采用HTTP REST通信，跨语言兼容性更好。单体架构在高并发下扩展性差，微服务可独立部署扩展，更符合电商系统演进需求。')
add_qa('为什么用JWT而不是Session？',
    'JWT是无状态认证，服务端不需存储Session，适合微服务架构。网关统一校验Token后转发，下游服务无需单独处理登录状态，扩展性好。缺点是无法主动失效，通过设置较短过期时间和Redis黑名单缓解。')
add_qa('前端为什么选Vue3而不是React？',
    'Vue3组合式API适合中小型项目快速开发，Element Plus组件库成熟，且个人对Vue技术栈更熟悉，能保证开发进度。对于本项目规模，Vue3是更高效的选择。')

add_title('二、推荐算法类', level=2)
add_qa('混合推荐0.6和0.4的权重如何确定？',
    '基于潮牌场景特点设定：风格偏好是核心决策因素，内容推荐直接匹配风格标签，准确性高，赋0.6；协同过滤能发现潜在兴趣但数据稀疏时准确性下降，赋0.4。后续可通过A/B测试或网格搜索调优。')
add_qa('如何解决新用户冷启动？',
    '三级策略：注册时引导选择风格标签直接做内容推荐；未选标签则展示热门商品兜底；产生行为后逐步过渡到混合推荐。保证新用户从首次访问就能获得有意义的推荐。')
add_qa('推荐算法的评价指标是什么？',
    '离线评价用准确率、召回率和F1值，划分训练集测试集对比推荐结果与实际购买行为；在线评价统计点击率和转化率。毕设阶段重点做离线评价，同时通过前端推荐理由的用户主观反馈辅助验证。')
add_qa('为什么用基于用户的协同过滤而不是基于物品的？',
    '潮牌场景中用户风格偏好稳定，相似风格用户的行为相似度高，基于用户的协同过滤能更好发现"风格相似的人也喜欢"的商品。后续可扩展基于物品的协同过滤进一步提升效果。')

add_title('三、系统架构类', level=2)
add_qa('微服务之间如何通信？服务挂了怎么办？',
    '采用OpenFeign声明式调用，基于HTTP REST。Nacos健康检查自动剔除异常实例，配合负载均衡。下单等关键链路用@Transactional保证一致性，服务调用失败则回滚。后续可引入Sentinel做熔断降级。')
add_qa('如何保证下单不超卖？',
    '采用数据库乐观锁：扣库存时用"UPDATE ... SET stock=stock-? WHERE id=? AND stock>=?"条件更新，影响行数为0则库存不足并回滚。并发量更大时可引入Redis分布式锁或消息队列削峰。')
add_qa('网关层具体做了什么？',
    '四项职责：路由转发（按路径前缀转发到对应服务）、JWT鉴权（白名单放行）、跨域处理（CORS配置）、请求日志。作为系统唯一入口，简化客户端调用，便于统一管控。')
add_qa('用户量增大时系统如何扩展？',
    '微服务可独立水平扩展：商品压力大就加商品服务实例，推荐压力大就加推荐服务实例，Nacos自动负载均衡。数据库可读写分离，热点数据用Redis缓存，静态资源部署CDN。架构已预留扩展点，无需重构。')

add_title('四、创新与特色类', level=2)
add_qa('项目创新点是什么？和普通电商有什么区别？',
    '三个创新点：一是面向潮牌场景的风格化混合推荐，比通用推荐更贴合用户决策逻辑；二是可解释推荐，每条推荐附带理由；三是沉浸式商品预览弹窗，参考高端设计网站的超排印交互，而非单调跳转。普通电商往往只做基础CRUD，本项目在算法和交互上做了差异化。')
add_qa('沙箱支付怎么实现？为什么不接真实支付？',
    '沙箱支付模拟完整支付流程：下单后跳转支付确认页，显示金额和余额，确认支付后扣减余额、更新订单状态。不接真实支付是因为支付宝/微信支付需要企业资质和商户号，个人毕设无法申请。沙箱支付完整演示了余额校验、支付处理、订单状态流转的闭环。')
add_qa('用户行为表记录什么？对推荐有什么用？',
    '记录用户ID、商品ID、行为类型（浏览/收藏/加购/购买）和时间，不同行为赋不同权重（浏览1、收藏3、加购5、购买10）。基于行为数据构建用户偏好向量，计算用户间Jaccard相似度，行为越丰富推荐越准确，同时用于统计热销商品作为冷启动兜底。')

add_title('五、可行性与风险类', level=2)
add_qa('微服务架构会不会太复杂导致毕设完不成？',
    '服务拆分粒度适中，只有4个业务微服务，功能边界清晰。SpringCloud组件成熟配置简单，目前已完成系统搭建和核心模块开发，系统已可运行。后续主要是完善细节和测试，时间安排可控。')
add_qa('系统性能瓶颈可能在哪？如何应对？',
    '三个可能瓶颈：推荐实时计算（预计算缓存定时更新）、数据库查询（加索引+Redis缓存热点）、网关并发（集群部署）。毕设阶段数据量小不会成为实际问题，但架构已预留优化空间。')

output_path = r'C:\Users\w2665\Desktop\毕设\tide-mall\开题答辩演讲稿与问答.docx'
doc.save(output_path)
print('文档已生成:', output_path)
