# 飞鹰越野 · 后端服务

## 项目简介

飞鹰越野后端服务，基于 RuoYi-Vue 的 Spring Boot 多模块工程，提供认证、权限和系统管理基础能力。与 feiying-admin 管理后台、feiying-app 用户端配套维护，越野业务接口与三端联调已完成。

业务代码位于 `com.ruoyi.feiying`（domain / mapper / service，映射文件在 `ruoyi-system/src/main/resources/mapper/feiying/`）；后台 CRUD 控制器在 `com.ruoyi.web.controller.feiying`，用户端匿名接口在 `com.ruoyi.web.controller.app`。本地开发的建库顺序和启动配置见下方快速启动。

当前仓库保留本地裁剪后的源码：不包含原 Vue 2 前端；定时任务与代码生成模块源码仍在，但已从主 Maven 构建与入口依赖中禁用。后端是模块化单体，不是微服务集群。

## 技术栈

| 类别 | 实际配置 |
| --- | --- |
| 语言与构建 | Java（编译目标 8）、Maven 多模块；本地环境 JDK 17 |
| 服务框架 | Spring Boot 2.5.15、Spring Security 5.7.14 |
| 数据访问 | MyBatis、PageHelper、Druid 1.2.27、MySQL |
| 认证与缓存 | JWT、Redis |
| 辅助能力 | Swagger 3、Apache POI、统一异常处理与日志 |

## 关联仓库

| 子项目 | 仓库 | 职责 |
| --- | --- | --- |
| 后端服务 | [feiying-backend](https://github.com/jiangyi3265/feiying-backend) | 接口、认证、权限、数据存储 |
| 管理后台 | [feiying-admin](https://github.com/jiangyi3265/feiying-admin) | Vue 3 管理界面，开发代理连接后端 |
| 用户端 | [feiying-app](https://github.com/jiangyi3265/feiying-app) | uni-app 微信小程序与 H5，已接入真实业务接口 |

## 快速启动

三端联调先启动本仓库，再分别启动 [管理后台](https://github.com/jiangyi3265/feiying-admin#快速启动) 和 [用户端](https://github.com/jiangyi3265/feiying-app#快速启动)。本地开发用独立的 MySQL 和 Redis，业务数据、上传文件、支付证书和生产密钥都不随仓库分发。

| 项目 | 本地地址 | 开发入口 |
| --- | --- | --- |
| Java 后端 | http://127.0.0.1:19083 | `ruoyi-admin`、`ruoyi-system` |
| 管理后台 | http://127.0.0.1:5173 | `src/views/feiying/` |
| 用户端 H5 | http://127.0.0.1:5174 | `src/pages/`、`src/api/` |

### 1. 准备本地环境

准备 JDK 17、Maven 3.9、MySQL 8.0 和 Redis。下面使用 PowerShell 7.2 或更高版本，假设 MySQL 和 Redis 已在本机默认端口运行。请在新目录克隆，避免加载其他工作目录下的 `config/application*.yml`。

```powershell
git clone https://github.com/jiangyi3265/feiying-backend.git
cd feiying-backend
$env:DB_HOST = '127.0.0.1'
$env:DB_PORT = '3306'
$env:DB_NAME = 'feiying_dev'
$env:DB_USERNAME = 'root'
$env:DB_PASSWORD = (Get-Credential -UserName $env:DB_USERNAME -Message '本机开发库密码').GetNetworkCredential().Password
$env:REDIS_HOST = '127.0.0.1'
$env:REDIS_DATABASE = '5'
$env:SERVER_ADDRESS = '127.0.0.1'
$env:SERVER_PORT = '19083'
```

Redis 若启用了密码，请另外设置 `REDIS_PASSWORD`。请使用空闲的 Redis 库，避免和其他项目共用登录态、字典等缓存。

### 2. 首次创建开发库

在同一终端执行一次。需要能运行 `mysql` 客户端，且本地账号有建库、建表、临时表和存储过程权限。

```powershell
./sql/init-dev.ps1 -Database $env:DB_NAME -Port $env:DB_PORT -User $env:DB_USERNAME
```

[初始化脚本](sql/init-dev.ps1) 只连接本机，先创建新库，同名库已存在时会停止。它按依赖顺序执行 3 个基础文件和 40 个增量文件，包含截至 2026-12-09 的商户字段。当前版本共 77 张表。无需导入旧版 `feiying_data.sql` 演示数据或重复运行已并入基线的迁移。新开发库没有线上会员、活动和订单。

**已有数据库不要运行初始化脚本。** 基础 SQL 包含删表操作。已有库升级前先备份，核对已应用的迁移，仅执行缺失的增量脚本。

### 3. 启动服务

`TOKEN_SECRET` 用于令牌签名。会员与同行人身份信息使用单独的 `FEIYING_MEMBER_IDENTITY_KEY`，格式为 32 字节随机数据的 Base64。以下两行仅在新开发环境首次生成密钥时使用。请在本机私密配置中安全保存并在以后启动时复用，丢失身份密钥将无法解密历史资料。

```powershell
$env:TOKEN_SECRET = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(48))
$env:FEIYING_MEMBER_IDENTITY_KEY = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
```

```powershell
mvn -DskipTests package
java -jar ruoyi-admin/target/ruoyi-admin.jar
```

启动后访问 [功能状态接口](http://127.0.0.1:19083/app/operations/features)。返回 `code=200` 即可继续联调。下次开发直接加载环境变量、复用开发库并启动服务。未设置 `SERVER_PORT` 时默认端口为 8080。

### 4. 联调业务功能

- 在管理后台的「团期与会员运营 → 功能开放设置」按需开启发现、活动路线、商城、车友广场和提现。新库默认关闭这些功能，活动或商城接口可能返回 409。新建活动保存为草稿后，还需发布才能在用户端显示。
- 后台初始管理员来自 `sql/ry_20250522.sql`，只用于本地开发。请为实际环境单独配置管理员和权限。
- 公开上传目录用 `UPLOAD_PATH` 配置。证件和合同用 `FEIYING_PRIVATE_DIR` 单独存放，不能放在公开目录下。
- 微信登录、支付、订阅消息和定时运营任务均需要独立配置。开发库联调无需接入真实商户。服务端配置入口见 `ruoyi-system/src/main/java/com/ruoyi/feiying/config/` 和 `operations/`。

### 本机配置与公开仓库

本机配置可放在根目录 `config/application.yml` 与 `config/application-druid.yml`，已被 Git 忽略，不随仓库分发。以项目根目录为工作目录启动时，Spring Boot 会读取这些外部配置；IDE 启动也应使用该工作目录。全新克隆按上述环境变量启动即可。

不要提交真实密码、签名密钥、数据库备份或本机 `config/` 文件。

## 目录说明

```text
ruoyi-admin/       应用入口与控制器
ruoyi-framework/   安全认证、Web 配置和基础设施
ruoyi-system/      系统业务与数据访问
ruoyi-common/      通用模型、工具与注解
ruoyi-quartz/      保留源码，当前不参与主构建
ruoyi-generator/   保留源码，当前不参与主构建
sql/              开发数据库初始化脚本
```

## 简历描述示例

基于 RuoYi-Vue 裁剪并组织飞鹰越野后端工程，采用 Spring Boot、Spring Security、MyBatis 与 Redis 构建认证和权限管理基础；按后端、管理后台、用户端分仓维护，并完成环境变量配置与启动文档整理。

请按本人实际参与范围调整表述，不将若依已有能力描述为从零自研，也不将尚未接入的业务接口写为已上线。

## 来源与许可

本项目基于 [RuoYi-Vue](https://gitee.com/y_project/RuoYi-Vue) 二次整理，保留原有 [MIT LICENSE](LICENSE) 与版权声明。新的提交历史用于独立维护，不改变原始代码来源。
