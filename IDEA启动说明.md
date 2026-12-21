# IDEA 启动说明

## 一、打开项目

用 IDEA 打开 **`C:\Users\w2665\Desktop\毕设\tide-mall`**（注意是根目录，不是 backend）。

IDEA 会自动识别 `backend/pom.xml` 为 Maven 项目。

---

## 二、必须先配置 Maven 本地仓库

**这一步不做，编译会报「找不到符号」**，因为项目配置了独立的依赖目录。

`File` → `Settings` → `Build, Execution, Deployment` → `Build Tools` → `Maven`

把 **Local repository** 改成：

```
C:\Users\w2665\Desktop\毕设\tide-mall\.m2repo
```

---

## 三、检查 JDK

`File` → `Project Structure` → `Project`

- SDK：**17**
- Language level：**17**

---

## 四、启动顺序（重要）

我已经生成好 6 个运行配置，在 IDEA 右上角的下拉框里能直接看到。

| 顺序 | 配置名 | 说明 |
|---|---|---|
| 1️⃣ | `1-tide-common` | **必须先跑一次**，把公共模块安装到本地仓库 |
| 2️⃣ | `2-tide-user` | 用户服务 8081 |
| 3️⃣ | `3-tide-product` | 商品服务 8082 |
| 4️⃣ | `4-tide-order` | 订单服务 8083 |
| 5️⃣ | `5-tide-recommend` | 推荐服务 8084 |
| 6️⃣ | `6-tide-gateway` | 网关 **8090** |

**为什么必须先跑 `1-tide-common`**：
其他 5 个服务都依赖 `tide-common` 这个模块。IDEA 单独启动某个服务时，是从本地 Maven 仓库拿 `tide-common` 的 jar 包。如果 `tide-common` 里有新改的字段（比如 `postCate`）但没重新 install，就会报「找不到符号」。

以后只要动过 `tide-common` 里的实体类，就重新跑一次 `1-tide-common`。

### ⚠️ 网关的启动参数

`6-tide-gateway` 已经配好了 `--spring.profiles.active=standalone`。

**如果这个参数丢了，网关会返回 500** —— 因为它默认走 Nacos 服务发现，而本项目没用注册中心，standalone 模式是直连各个服务的。

---

## 五、启动前端

前端不用 IDEA。

```powershell
cd C:\Users\w2665\Desktop\毕设\tide-mall\frontend
npm run dev
```

然后浏览器打开 `http://localhost:5173`

（如果要用打包后的版本，先 `npm run build`，再用 `python serve.py 5173` 启动 `dist` 目录）

---

## 六、访问地址

| 用途 | 地址 |
|---|---|
| 前端页面 | http://localhost:5173 |
| 网关接口 | http://localhost:8090/api |

**前端所有请求都走网关 8090**，不要直连 8081-8084。

---

## 七、测试账号

密码统一 `123456`

| 账号 | 角色 | 说明 |
|---|---|---|
| `admin` | 管理员 | 审批开店、营销管理、商品管理、看板 |
| `shop1` ~ `shop6` | 商家 | 6 个店铺的店主 |
| `zhang` / `chen` / `sun` / `zhou` 等 | 普通用户 | 购物、发帖、抽签 |
| `li` | 商家 | 通过「申请开店」审批变成商家，店铺 id=7 |

---

## 八、常见问题

### 端口被占用

```powershell
# 查占用
Get-NetTCPConnection -LocalPort 8090 -State Listen

# 按 PID 杀掉（把 PID 换成实际的）
Stop-Process -Id <PID> -Force
```

### 数据库连不上

数据库是 **`tide_mall`**，用户名 `root`，密码 `123456`。

配置在 `backend/*/src/main/resources/application.yml` 里。

### Redis 连不上

推荐服务和抽签功能用到 Redis，默认 `localhost:6379`，无密码。

如果 Redis 没启动，抽签会降级到数据库模式（仍能参与，但防超卖能力弱一些）。

### 前端空白页

按 F12 看控制台报错。常见原因是网关没启动，或者网关没带 `standalone` 参数。

---

## 九、模块说明

```
tide-mall
├── backend
│   ├── tide-common     公共模块：实体类、结果封装、异常、JWT 工具
│   ├── tide-gateway    网关 8090：路由转发 + 鉴权过滤
│   ├── tide-user       用户 8081：登录注册、好友、动态社区、AI 助手
│   ├── tide-product    商品 8082：商品、店铺、抽签、商家营销
│   ├── tide-order      订单 8083：下单、购物车、地址、优惠券、物流、评价
│   └── tide-recommend  推荐 8084：ItemCF 协同过滤、内容推荐、热度
├── frontend            Vue 3 + Vite
└── sql                 数据库脚本（已全部执行）
```