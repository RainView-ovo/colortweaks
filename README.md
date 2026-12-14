<div align="center">

<img src="docs/icon.svg" width="96" height="96" alt="ColorTweaks Icon" />

# ColorTweaks

**面向 ColorOS 16 的聚合优化 Xposed 模块，专注系统与内置应用体验增强。**

![Platform](https://img.shields.io/badge/ColorOS-16.0.2%20(Android%2016)-0078D7?style=flat-square)
![Device](https://img.shields.io/badge/Tested%20on-OnePlus%20Ace%203%20Pro-EB0028?style=flat-square)
![Framework](https://img.shields.io/badge/Xposed-libxposed%20API%20102%20%7C%20LSPosed-4CAF50?style=flat-square)
![Version](https://img.shields.io/badge/Version-26.12.14-informational?style=flat-square)
![License](https://img.shields.io/badge/License-GPLv3-blue?style=flat-square)

</div>

---

## 📢 更名公告与旧版迁移

原 **BetterColorOS** 现已正式更名为 **ColorTweaks**（包名由 `net.rainview.bettercoloros` 变更为 `net.rainview.colortweaks`）。此次更名主要是为了避免与已有同名项目冲突和混淆。

本次调整仅涉及项目名称、包名及标识，**原有功能与维护节奏均保持不变**（后续更新将统一使用新名称）。感谢大家一直以来的支持！

由于包名变更，Android 系统无法直接覆盖安装，请按以下步骤从旧版平滑迁移：
1. **导出旧版配置**：在旧版 `BetterColorOS` 首页导出配置为 `.json` 备份文件。
2. **安装并启用新版**：安装 **ColorTweaks** APK，在 LSPosed 管理器中启用新模块并重新勾选作用域。
3. **导入配置**：打开 **ColorTweaks** 导入刚才导出的 `.json` 文件（已兼容旧包名导出的配置格式）。
4. **清理旧版**：停用并卸载旧版 `BetterColorOS`，最后重启对应的作用域应用（若启用了系统框架功能需重启设备）。

---

## ✨ 亮点功能

以下为部分代表性功能，更多细项可在模块内按需开启：

- **移除应用与小程序跳转弹窗**：屏蔽应用间及小程序跳转时的「XX 想要打开 XX」二次确认弹窗。
- **跟随壁纸莫奈取色**：重新启用系统级壁纸动态取色（Monet），自动提取壁纸色板并实时生效。
- **移除读取应用列表权限白名单**：解除系统内置白名单豁免，允许在权限管理中自由管控全部第三方应用的「读取应用列表」权限。
- **设置显示应用占用大小**：在「设置 → 应用管理」列表右侧直观显示每个应用的存储占用大小。
- **验证码一键全部输入**：点击短信验证码气泡时直接一次性填充完整验证码，取消逐位延迟输入。
- **隐藏搜狗输入法 AI 写作图标**：隐藏搜狗输入法定制版键盘顶部工具栏中的 AI 写作入口。

---

## 📱 环境要求与使用说明

### 运行环境
- **系统与机型**：仅针对 **ColorOS 16.0.2（Android 16）** 进行适配，实测机型为 **一加 Ace 3 Pro**（其他系统版本或机型未适配与验证，不保证兼容）。
- **框架要求**：设备已获取 Root 权限，并安装支持 `libxposed` API 102 的 Xposed 框架（推荐 **LSPosed**）。

### 推荐勾选的作用域
模块已声明静态作用域，在 LSPosed 中启用模块时建议按需勾选以下作用域：

| 作用域名称 | 包名 | 说明 |
| :--- | :--- | :--- |
| 系统框架 | `system` | 应用及小程序跳转弹窗移除（首次启用模块或更新后需重启设备生效） |
| 系统界面 | `com.android.systemui` | 跟随壁纸莫奈取色（Monet 动态取色） |
| 设置 | `com.android.settings` | 应用管理、停用免密、更新入口、版本卡片及设置内嵌入口 |
| 系统桌面 | `com.android.launcher` | 桌面卡片与小组件防误触锁定 |
| 常用信息与密码 | `com.coloros.codebook` | 短信验证码一键填充与自定义输入延迟 |
| 权限管理 | `com.oplus.securitypermission` | 读取应用列表权限白名单移除 |
| 搜狗输入法定制版 | `com.sohu.inputmethod.sogouoem` | 隐藏键盘顶部 AI 写作图标 |

### 三步安装与激活
1. **安装模块**：下载并安装 ColorTweaks APK。
2. **启用作用域**：打开 LSPosed 管理器，启用 ColorTweaks 并勾选你需要优化的应用作用域。
3. **配置并重启**：打开 ColorTweaks 开启所需功能开关，随后强行停止并重启对应的作用域应用即可生效（各作用域页面右上角提供快捷重启按钮；「系统框架」首次启用或更新模块后需重启设备）。

---

## 🤖 开发背景与维护说明

> **请在使用或反馈前阅读本节说明：**

- **AI 辅助开发声明**：本项目由作者通过 **AI Vibe Coding** 辅助开发完成，个人编码经验有限，主要负责需求设计、功能规划与真机实测验证。
- **反馈与建议（Issue）**：受限于个人精力与技术能力，**不保证所有反馈都能得到修复或及时回复**（尤其是非适配机型/系统版本的问题）。Issue 主要用于记录已知兼容情况与收集功能灵感，反馈问题时建议附上以下信息以便参考或借助 AI 尝试排查：
  1. **机型与 ColorOS 具体版本号**（例如：ColorOS 16.0.2.xxx）
  2. **LSPosed 版本及对应的模块日志**
  3. **详细的复现步骤**（最好能附带截图或录屏）
- **关于贡献**：本项目为个人自用与分享性质，受限于精力与技术栈，暂不接受外部 Pull Request。如需自定义功能，欢迎直接 Fork 修改使用。

---

## ⚠️ 风险提示与免责声明

- 本模块涉及对系统框架（`system`）及系统核心内置应用的 Hook 修改，**使用前请务必备份重要数据**。
- 因系统版本差异、第三方模块冲突或不当操作导致的系统异常、卡开机或数据丢失，作者不承担任何责任。
- **救砖思路**：若启用模块后出现无法开机或系统桌面持续崩溃，可通过以下方式恢复：
  - **LSPosed 安全模式**：在开机过程中按住音量键或通过 LSPosed 支持的快捷键触发禁用模块。
  - **ADB / Recovery**：连接电脑使用 ADB 或进入自定义 Recovery（如 TWRP）禁用或卸载 ColorTweaks / LSPosed 模块后重启设备。

---

## 🙏 致谢与开源协议

### 开源致谢
本项目基于以下优秀的开源项目构建：
- [libxposed API](https://github.com/libxposed/api) & [libxposed Service](https://github.com/libxposed/service) — 现代 Xposed API 标准接口与远程配置服务（Apache-2.0）
- [DexKit](https://github.com/LuckyPray/DexKit) — 高性能运行时 DEX 字节码检索库（LGPL-3.0 / Apache-2.0）
- [COUI KMP](https://github.com/suqi8/coui) — ColorOS 风格 Compose Multiplatform 组件库（Apache-2.0）
- [Jetpack Compose](https://developer.android.com/jetpack/compose) & AndroidX — 现代化 Android UI 工具包（Apache-2.0）

### 开源协议
本项目采用 [GNU General Public License v3.0 (GPL-3.0-or-later)](LICENSE) 开源。
