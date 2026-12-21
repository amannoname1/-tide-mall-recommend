# TIDE 潮牌电商个性化推荐系统

> 基于 **Spring Cloud 微服务架构** 的潮牌垂直电商平台 —— 本科毕业设计《基于 SpringCloud 的潮牌电商个性化推荐系统的设计与实现》
>
> 作者：吕文熙 · 学号 202316510133 · AI 工程师学院

一套可完整运行的潮牌电商系统：商品浏览、店铺与抽签发售、购物车下单、支付与物流、评价、社区动态、好友私信、AI 穿搭助手，以及核心亮点 **混合推荐引擎**（内容推荐 + ItemCF 协同过滤 + 冷启动 + 可解释推荐 + 推荐反馈闭环）。

---

## 目录

- [系统架构](#系统架构)
- [技术栈](#技术栈)
- [功能列表](#功能列表)
- [推荐引擎设计](#推荐引擎设计)
- [模块与端口](#模块与端口)
- [快速开始](#快速开始)
- [环境变量与密钥](#环境变量与密钥)
- [测试账号](#测试账号)
- [核心接口](#核心接口)
- [目录结构](#目录结构)
- [毕业设计文档](#毕业设计文档)
- [License](#license)

---

## 系统架构

```
                          ┌──────────────┐
       浏览器 / Vue 3 ───▶ │  API 网关     │  :8090
       (Vite :5173 代理)   │  Gateway     │  JWT 鉴权 · 路由 · CORS
                          └──────┬───────┘
              ┌──────────────────┼──────────────────┬──────────────────┐
              ▼                  ▼                  ▼                  ▼
      ┌──────────────┐   ┌──────────────┐   ┌──────────────┐   ┌──────────────┐
      │  用户服务     │   │  商品服务     │   │  订单服务     │   │  推荐服务     │
      │  tide-user   │   │ tide-product │   │  tide-order  │   │tide-recommend│
      │    :8081     │   │    :8082     │   │    :8083     │   │    :8084     │
      └──────┬───────┘   └──────┬───────┘   └──────┬───────┘   └──────┬───────┘
             └──────────────────┴──────────┬───────┴──────────────────┘
                                          ▼
                     ┌─────────────────────────────────────┐
                     │  MySQL 8 (tide_mall) · Redis · Nacos │
                     └─────────────────────────────────────┘
```

- 网关统一入口，前端只访问 `:8090/api/**`，不直连后端服务；
- 服务间通过 **OpenFeign** 调用，推荐服务对商品服务有熔断降级（`ProductFeignClientFallbackFactory`）；
- **行为数据上行、推荐结果下行**：浏览/收藏/加购/下单行为经订单服务写入 `user_behavior`，推荐服务定时预计算（`RecommendPrecomputeJob`）并缓存热点与相似矩阵。

## 技术栈

| 层 | 技术 |
|---|---|
| 后端框架 | Spring Boot 3.3.5 / Spring Cloud 2023.0.3 / Spring Cloud Alibaba 2023.0.1.0 |
| 微服务组件 | Spring Cloud Gateway · OpenFeign · Nacos 注册中心（可选） · Sentinel |
| ORM | MyBatis-Plus 3.5.7 |
| 鉴权 | JWT (jjwt 0.11.5) + BCrypt |
| 缓存与并发控制 | Redis（热点商品、推荐结果、抽签 Lua 原子脚本防超卖） |
| 数据库 | MySQL 8.0（库名 `tide_mall`） |
| 前端 | Vue 3 + Vite 5 + Pinia + Vue Router + Element Plus + ECharts + Axios |
| 推荐算法 | 基于内容的推荐（标签/风格/价格带相似度）+ ItemCF 协同过滤 + 热度过期衰减 + 加权融合 |
| JDK | 17 |

## 功能列表

<details>
<summary><b>消费者端</b></summary>

- 首页个性化推荐流、猜你喜欢、热门榜单
- 商品列表多条件筛选（风格/品类/品牌/价格/关键词）+ 排序 + 分页
- 商品详情：相似款推荐、搭配推荐、尺码助手、正品认证、价格历史
- 收藏、浏览足迹、购物车
- 下单、支付、物流跟踪、确认收货、退换货
- 评价打星与评价投票、评价内容过滤（`ContentGuard`）
- 限量抽签发售（Lua 脚本原子扣减，防超卖）
- 优惠券领取与使用
- 社区动态（发帖、点赞、评论、关联商品）
- 好友、私信、消息中心
- AI 潮流穿搭助手（DeepSeek，可降级为本地商品检索）
- 手机验证码登录（阿里云短信，可降级为本地模拟）
- 申请开店、发布个人闲置
</details>

<details>
<summary><b>商家 / 企业 / 管理员端</b></summary>

- 商家：接单/拒单（自动退款）、发货、确认运输完成、发券、限量活动、店铺管理
- 企业/品牌方：个人闲置审核（通过/驳回）、发布官方商品、经营统计
- 管理员：开店审批、营销管理（平台券/抽签开奖）、商品管理、经营看板、趋势分析
</details>

## 推荐引擎设计

`tide-recommend` 是系统的核心特色模块，主要构成：

| 策略 | 实现要点 |
|---|---|
| **内容推荐** | 基于用户偏好标签 + 历史交互商品的风格/品牌/品类/价格带，计算内容相似度 `sim(item, item)` |
| **协同过滤** | ItemCF：由 `user_behavior` 构建用户-商品交互矩阵，行为加权（浏览 < 收藏 < 加购 < 购买）+ 时间衰减 |
| **混合排序** | 两路得分加权融合，再叠加热度、新品与多样性调节因子，按规则去重与打散 |
| **冷启动** | 新用户：注册偏好标签 + 热门潮牌兜底；新商品：内容相似度曝光 |
| **可解释性** | 每条推荐返回推荐理由（如 "根据您偏好的'街头'风格推荐"、"和您风格相似的用户也喜欢"） |
| **反馈闭环** | `recommendation_feedback` 记录曝光/点击/转化，供后续离线评估 |
| **预计算与缓存** | `RecommendPrecomputeJob` 定时生成 `item_hot` / `item_sim`，结果写入 Redis，降低在线时延 |
| **评估指标** | 离线准确率、召回率、F1 值（见毕业设计第四章实验） |

## 模块与端口

| 模块 | 端口 | 说明 |
|---|---|---|
| `tide-gateway` | **8090** | API 网关：路由转发 + JWT 鉴权 + CORS（默认 `standalone` 直连模式） |
| `tide-user` | 8081 | 用户、登录注册、好友、动态社区、AI 助手、短信 |
| `tide-product` | 8082 | 商品、品牌、店铺、抽签、企业/闲置、商家营销 |
| `tide-order` | 8083 | 购物车、订单、地址、优惠券、物流、评价、行为采集、统计 |
| `tide-recommend` | 8084 | 混合推荐引擎、相似推荐、热度预计算 |
| `tide-common` | — | 公共模块：实体、统一响应 `Result`、异常、JWT 工具、Redis 帮助类 |
| 前端 Vite | 5173 | Vue 3 开发服务器，`/api` 代理到网关 8090 |
| MySQL | 3306 | 库名 `tide_mall` |
| Redis | 6379 | 无密码 |
| Nacos | 8848 | 默认关闭（`NACOS_ENABLED=false`） |

## 快速开始

### 前置条件

- JDK 17+、Maven 3.9+、Node.js 18+、MySQL 8.0、Redis（可选，推荐为空时降级）、Nacos（可选）

### 1. 初始化数据库

```bash
# 全新库：建表 + 示例数据
mysql -uroot -p < sql/init.sql

# 已有旧版演示库：按顺序执行升级脚本
# sql/upgrade_storefront.sql → sql/update_catalog_content.sql → ...
```

### 2. 配置环境变量

```powershell
# 复制 .env.example 为 .env，或直接设置环境变量（至少配置数据库密码）
$env:MYSQL_PASSWORD = "your-password"
$env:JWT_SECRET     = "a-long-random-string"
```

### 3. 编译后端

```bash
cd backend
mvn clean install -DskipTests
```

> 若使用 IDEA 并指定了自定义本地仓库（如 `.m2repo`），需在 *Settings → Build Tools → Maven → Local repository* 中同步设置。
> 首次启动请先安装 `tide-common`（`mvn -pl tide-common install`），否则其他模块会报「找不到符号」。

### 4. 启动后端

```bash
# 分别启动，顺序不限（网关建议最后启动）
java -jar tide-user/target/tide-user-1.0.0.jar
java -jar tide-product/target/tide-product-1.0.0.jar
java -jar tide-order/target/tide-order-1.0.0.jar
java -jar tide-recommend/target/tide-recommend-1.0.0.jar
java -jar tide-gateway/target/tide-gateway-1.0.0.jar --spring.profiles.active=standalone
```

> 网关默认走 `standalone` 直连各服务；未开启注册中心时**必须**带该参数，否则会因找不到 Nacos 返回 500。
> Windows 下也可使用仓库根目录的 `start-all.ps1` / `start-all.cmd` 一键启动。

### 5. 启动前端

```bash
cd frontend
npm install
npm run dev          # 默认 http://localhost:5173
# 网关不在 8090 时：
# GATEWAY=http://localhost:8090 npm run dev
```

浏览器打开 <http://localhost:5173>，使用下方测试账号登录。

## 环境变量与密钥

本项目**不包含任何真实密钥**，所有敏感配置均通过环境变量注入（`${VAR:默认值}` 语法）：

| 变量 | 作用 | 留空时行为 |
|---|---|---|
| `MYSQL_URL` / `MYSQL_USERNAME` / `MYSQL_PASSWORD` | 数据库连接 | 使用本地默认值，请务必修改 |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_DB` | Redis 连接 | 本地 6379 |
| `JWT_SECRET` | JWT 签名密钥（各服务必须一致） | 使用演示密钥，**生产环境必须修改** |
| `DEEPSEEK_API_KEY` | AI 潮流助手 | 自动降级为本地商品检索 |
| `SMS_ACCESS_KEY_ID` / `SMS_ACCESS_KEY_SECRET` / `SMS_TEMPLATE_CODE` | 阿里云短信 | 降级为本地模拟验证码（打印到日志） |
| `NACOS_ENABLED` / `NACOS_ADDR` | 服务注册发现 | 关闭 |

短信密钥参考模板见 [`sms-env.ps1`](sms-env.ps1)（示例文件），复制为 `sms-env.ps1` 并填写真实值，该文件已在 `.gitignore` 中忽略。

## 测试账号

密码统一 `123456`（演示数据，详见 [测试账号清单.md](测试账号清单.md)）：

| 账号 | 角色 | 说明 |
|---|---|---|
| `admin` | 管理员 | 商品管理、开店审批、营销管理、经营看板 |
| `zhang` | 消费者 | 主测试号，有订单/收藏/优惠券/评价 |
| `shop1` ~ `shop6` | 商家 | 6 家店铺店主 |
| `nike` / `jordan` / `adidas` 等 | 企业品牌方 | 闲置审核、官方商品发布 |

## 核心接口

所有请求经网关 `http://localhost:8090`，统一返回 `{ code, message, data }`。

| 方法 | 路径 | 说明 | 鉴权 |
|---|---|---|---|
| POST | `/api/user/login` | 登录 | 免 |
| POST | `/api/user/register` | 注册 | 免 |
| GET | `/api/product/list` | 商品分页筛选 | 免 |
| GET | `/api/product/{id}` | 商品详情 | 免 |
| GET | `/api/recommend/home` | 首页个性化推荐 | 免（登录后个性化） |
| GET | `/api/recommend/similar` | 相似商品推荐 | 免 |
| POST | `/api/order/cart/add` | 加入购物车 | JWT |
| POST | `/api/order/create` | 创建订单 | JWT |
| POST | `/api/order/behavior` | 记录用户行为 | JWT |
| POST | `/api/product/save` | 商品新增/编辑 | JWT（管理员） |

## 目录结构

```
tide-mall/
├── backend/                       # 后端 Maven 多模块工程
│   ├── pom.xml
│   ├── tide-common/               # 实体 / Result / 异常 / JWT / Redis
│   ├── tide-gateway/              # API 网关 :8090
│   ├── tide-user/                 # 用户服务 :8081
│   ├── tide-product/              # 商品服务 :8082
│   ├── tide-order/                # 订单服务 :8083
│   └── tide-recommend/            # 推荐服务 :8084（ItemCF + 内容推荐）
├── frontend/                      # Vue 3 + Vite 前端
│   ├── src/api/                   # Axios 封装与接口定义
│   ├── src/router/                # 路由与登录守卫
│   ├── src/components/            # 导航栏 / 商品卡片
│   ├── src/views/                 # 40+ 页面（含 admin/、merchant 相关）
│   └── public/img/                # 商品与品牌图片
├── sql/                           # 建库建表、演示数据与增量升级脚本
├── docs/                          # 毕业设计相关材料
├── .env.example                   # 环境变量模板
├── sms-env.ps1                    # 短信环境变量示例（不含真实密钥）
├── start-all.ps1 / start-all.cmd  # Windows 一键启动脚本
└── LICENSE
```

## 毕业设计文档

| 文档 | 说明 |
|---|---|
| [毕业论文开题报告](docs/202316510133-吕文熙-基于SpringCloud的潮牌电商个性化推荐系统的设计与实现-开题报告.docx) | 选题依据、国内外研究综述、研究目标与内容、进度安排 |
| [开题答辩演讲稿与问答](docs/开题答辩演讲稿与问答.docx) | 开题答辩讲稿与预设答辩问题 |
| [IDEA 启动说明](IDEA启动说明.md) | IDEA 打开、Maven 仓库与运行配置 |
| [运行与答辩手册](运行与答辩手册.md) | 本地运行、演示路径与答辩要点 |
| [测试账号清单](测试账号清单.md) | 管理员/消费者/商家/企业全套测试账号与演示路径 |

## License

本项目基于 [MIT License](LICENSE) 开源，仅用于学习与毕业设计展示。
商品图片仅用于本地演示，版权归各品牌方所有。