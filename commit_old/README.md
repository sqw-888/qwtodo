# 校园拼单助手：团队开发交接包

快照日期：2026年12月1日。把本压缩包完整解压后，将整个项目文件夹交给你的 AI 编程工具，不要只给一个页面。

## 先看什么

1. 人先看 `docs/01_产品使用与当前功能.txt`，了解一次拼单如何完成。
2. 配置环境看 `docs/02_环境安装与启动.md`。
3. AI 先读根目录 `AGENTS.md`，再读 `docs/03_AI接手与协作.md` 和 `docs/04_接口与数据入口.md`。
4. 本次整理及验证结果见 `docs/05_打包与验证记录.md`。

## 本包包含

| 目录 | 用途 |
| --- | --- |
| 用户端 | 当前实际使用的 Uni-app / Vue 3 / TypeScript 页面，先运行 H5 |
| 管理端 | Vue 3 / Element Plus 管理后台，包含拼单举报受理 |
| 后端 | Java 17 / Spring Boot 3.2.10 / MyBatis，含测试和中英文 OCR 模型 |
| 数据库 | 24 张原项目基础表结构，只有结构，没有用户、账单、收款码或管理员数据 |
| scripts | 环境检查、初始化数据库、创建首个管理员、分别启动三项服务、接口自检 |
| 配置 | 本机配置示例；每个人独立填写，不共享密码 |
| docs | 产品说明、环境步骤、AI 接手、接口入口、验证记录 |
| 骑手端、参考资料 | 原项目参考代码与 HTML；当前拼单流程不需要启动骑手端 |

## Windows 最短启动路径

先安装 JDK 17、Maven、MySQL 8、Node.js（22.12 及以上兼容版本）和 pnpm，确保 `java`、`mvn`、`mysql`、`node`、`pnpm` 在 PATH 中。本次打包机使用 Node 24.21.0、pnpm 11.25.0；完整版本记录见验证文件。首次下载依赖需要网络。

在项目根目录打开 PowerShell：

```powershell
# 只复制一次，按自己的 MySQL 账号、密码和端口修改文件。
Copy-Item ./配置/local.example.ps1 ./配置/local.ps1
notepad ./配置/local.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File ./scripts/00-check.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File ./scripts/01-init-db.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File ./scripts/02-create-admin.ps1
```

分别打开三个 PowerShell 窗口，各自在项目根目录运行：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File ./scripts/10-backend.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File ./scripts/11-user.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File ./scripts/12-admin.ps1
```

用户端：<http://127.0.0.1:5173/>；管理端：<http://127.0.0.1:5174/>；后端：1000 端口。不要把后端根路径当成网站首页，它可能返回 404。

首次注册两个不同的用户账号，执行 A 发布 → B 加入 → 各自选餐 → A 锁定并外部下单 → 上传实付截图 → 发布分摊 → 双方确认 → B 补款登记 → A 核对收款 → A 确认结束。自检脚本可自动产生明确标注的测试记录，不发生真实付款。

## 每人独立完成一个功能的前后端

本次交接按功能分工：同一名成员完成自己模块的页面、接口、数据表和联调，不拆成前端岗与后端岗。每人本地使用自己的数据库；最终通过 Git 分支或模块补丁合并。不要直接互相覆盖整个 `src` 文件夹。

当前核心流程已包括成员私有收款码、账单和金额确认、对账记录、发起人最终结束、举报双方说明与后台受理。手机号登录、通用私信、成员取餐协作属于后续工作；论坛可选；AI 助手暂不安排。真实付款在微信/支付宝等外部进行，本站保留对账记录。

## 交接包与公网发布的区别

这是可以直接发给组员的源码开发包。局域网多人实验可按文档启动；部署公网需另行配置 HTTPS、数据库账号、反向代理和登录安全。原账号模块仍沿用原项目的明文密码比较，正式面向公众使用前应升级密码哈希并迁移旧账号。原商城的模拟支付、财务及骑手模块不能当成拼单的真实支付或外部骑手同步。
