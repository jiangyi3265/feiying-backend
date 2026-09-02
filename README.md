# 飞鹰越野 · 后端服务

## 项目简介

飞鹰越野后端服务，基于 RuoYi-Vue 的 Spring Boot 多模块工程，提供认证、权限和系统管理基础能力。与 feiying-admin 管理后台、feiying-app 用户端配套维护；越野业务接口仍待扩展，用户端当前使用 mock 数据，尚未完成三端业务联调。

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
| 用户端 | [feiying-app](https://github.com/jiangyi3265/feiying-app) | uni-app 微信小程序与 H5，当前为 mock 演示 |

## 快速启动

准备 JDK 17、Maven 3.9、MySQL 8 与 Redis；确保 `java`、`mvn`、`mysql` 可执行，先启动 MySQL 和 Redis。若 Maven 安装的是其他 JDK，请通过 `mvn -version` 检查实际运行环境。

```sh
git clone https://github.com/jiangyi3265/feiying-backend.git
cd feiying-backend
mysql -u root -p
```

在 MySQL 客户端初始化一个**新的开发数据库**，不要对已有业务数据库执行初始化脚本：

```sql
CREATE DATABASE feiying DEFAULT CHARACTER SET utf8mb4;
USE feiying;
SOURCE sql/ry_20250522.sql;
EXIT;
```

在项目根目录通过 PowerShell 设置当前进程的环境变量并启动：

```powershell
$env:DB_NAME = 'feiying'
$env:DB_USERNAME = 'root'
$dbCredential = Get-Credential -UserName 'root' -Message '输入本机 MySQL 密码'
$env:DB_PASSWORD = $dbCredential.GetNetworkCredential().Password
$secretBytes = New-Object byte[] 48
$secretGenerator = [Security.Cryptography.RandomNumberGenerator]::Create()
$secretGenerator.GetBytes($secretBytes)
$secretGenerator.Dispose()
$env:TOKEN_SECRET = [Convert]::ToBase64String($secretBytes)
mvn -DskipTests package
java -jar ruoyi-admin/target/ruoyi-admin.jar
```

后端默认监听 `http://localhost:8080`，接口文档入口为 `/swagger-ui/index.html`。随后按照管理后台 README 启动前端。初始化 SQL 中的管理员与若依演示数据仅供本机开发；对外部署前必须替换默认账户密码并完善部署安全配置。

可选环境变量：`DB_HOST`、`DB_PORT`、`REDIS_HOST`、`REDIS_PORT`、`REDIS_PASSWORD`、`SERVER_PORT`、`UPLOAD_PATH`。`TOKEN_SECRET` 在全新克隆时必填；重启应沿用同一安全保存的值，否则旧令牌失效。Druid 控制台在公开默认配置中关闭。

### 本机配置与公开仓库

原开发机的完整配置保存在根目录 `config/application.yml` 与 `config/application-druid.yml`，已被 Git 忽略，不随仓库分发。以项目根目录为工作目录启动时，Spring Boot 会读取这些外部配置；IDE 启动也应使用该工作目录。全新克隆按上述环境变量启动即可。

不要提交真实密码、签名密钥、数据库备份或本机 `config/` 文件。依赖版本沿用现有项目，本次仓库整理不代表完成了生产安全审计。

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
