# ModularUI Extra：移植计划与验收

1.12.2 UF 是共享功能的开发主线。保持原 Gradle 工程、Mod 入口和单 JAR，不安装 Extra。
Extra 仅读取同一 checkout 的源码，在临时目录适配包名和目标 API；升级 UF 后必须重新验收。
本轮基线为 f2aa721 到 22e4aa7，涉及 229 个主源码文件，不等于 229 项独立功能。

| 目标 | 测试组合 | 玩家安装 |
| --- | --- | --- |
| 1.12.2 | UF 3.3.0 | 仅 UF |
| 1.7.10 | Forge 10.13.4.1614、ModularUI2 2.4.7、GTNHLib 0.12.19、UniMixins 0.3.1 | 官方 MUI2 及其依赖 + 对应 Extra |
| 1.20.1 | Forge 47.4.3（编译 47.3.0）、ModularUI Modern 3.3.1 | 官方 Modern 及其依赖 + 对应 Extra |

## 构建与测试

从 extra 目录运行。需要 Python 3、curl、JDK 21（Gradle、javac、jar）；MUI_JAVA8 和 MUI_JAVA17 分别设置为相应 Java 可执行文件路径。首次构建下载依赖并校验 SHA-256。
源码适配依赖 UF 文件结构，升级后需检查生成的代码，不能只依赖编译结果。

~~~powershell
# 先在仓库根目录执行 UF 回归
.\gradlew.bat test --rerun jar relocateModernConfigDeps
cd extra
python build.py
# 以下只针对已准备好的独立 PrismLauncher 实例，运行前先关闭对应客户端
.\qa.ps1
# 或在两端各创建一个新的临时测试世界，进入世界并安装协议模板
.\qa.ps1 -World
~~~

输出 build/modularui-extra-0.1.0-{1.7.10,1.20.1}.jar。只安装对应平台包，不能混用。
编译期 Minecraft 签名类只用于解析官方 MUI 方法，不打进 JAR。构建检查所有 class 的包前缀并打包根 LICENSE。
开发用包尚未发布，生产分发前要提供对应源码和依赖许可。

QA 脚本使用 MUIExtra-QA-1710、MUIExtra-QA-1201 两个实例。安装上表依赖，在实例 JVM 参数中加入 -Dmuiextra.demo=true。
该开关启用 F8 示例；自动化另需脚本临时放入的 muiextra-qa.enabled，建档另需 muiextra-world.enabled。
脚本覆盖专用实例中的同名 Extra，校验 SHA-256，检查 PASS/FAIL 和三个截图标记，结果保存到 build/runtime-*.log、build/*-muiextra-*.png。
不会删除存档或关闭客户端。旧版客户端关闭窗口后可能残留 Java 进程，检查实例再处理。
前端类型检查在 tools/xml-preview-quasar 下运行 npm run typecheck，不能代替游戏画面验收。

## 实现边界

- runtime_sources.py：UF DOM、事件、组件、状态、XML、CSS/JSON、诊断、文本后端注册和文档同步会话。目标 API 位于 cc.sirrus.muiextra，不提供 UF 原包名的二进制兼容。
- PanelXml / ExtraPanels：read 解析自带资源，project 可投影调用方用 MuiDocumentCompiler 编译的连接节点；create 接收动作表和可变字段表。调用方在界面销毁后 close 文档。行列、网格按像素计算，列表使用滚动容器；布局并非 UF 完整样式引擎。物品槽、流体槽要求 bind。
- ModernConfigScreen：九类配置草稿、虚拟列表、过滤、整数滑块、颜色选择器和枚举菜单；非整数数值仍用文本。调用方管理 ConfigFile 生命周期。
- navigation_sources.py：路径和 DOM 句柄、视口裁剪、动作与滚动找回。移除节点后旧句柄失效，不等同于增量重建原生控件树。
- sync_sources.py：固定通道、客户端和服务端会话、协议工厂和模板。安装结果由调用方保留，容器创建后需向 verifyContainerSlots 传入实际槽列表。原 DocumentSyncTest 的处理器复用断言在真实客户端里运行，其他断言在 JUnit 中运行。

## 发布前剩余验收

1. 完成动态 DOM 增删、重排和销毁，补全样式恢复、检查器、键鼠焦点、文本后端实际绘制和编辑器输入验证。
2. 使用独立服务端和客户端验证真实开窗握手、断线清理、物品与流体槽同步、协议不匹配拒绝；当前会话往返为 Netty 内存回环，进世界只验证客户端安装。
3. 补齐分层设置、卡片、父页面与暂停行为、十进制编辑、菜单和分页导航；验证物理键鼠、不同 GUI 缩放和资源重载。
4. 对照 UF 运行 1.12.2 实机回归，检查 JEI/NEI、整合包和性能。版本专属补丁按目标复现，不直接搬运 Outlands 代码。

## 2026-12-16 本地验收记录

- UF：JDK 21 执行 test --rerun jar，114 项通过，0 跳过。3.3.0 主包保留 ModernConfig，无 muiextra 类。
- Extra：Java 8 和 17 各 41 项 JUnit 通过，另有 GateTest、PanelTest。XML 预览前端通过 typecheck。
- 两端 qa.ps1 -World 均通过 9 个客户端检查点。854×480 帧缓冲截图已人工核对：配置页和九控件示例布局一致，字体有少量差异。代码编辑器仅验证创建与显示。
- 客户端探针调用实际控件方法，未模拟系统键鼠。测试世界使用真实玩家安装协议并检查处理器身份，未进行跨进程联机。
