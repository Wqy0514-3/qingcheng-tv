# 第三方组件声明

青橙TV（QingChengTV）整体以 **GPL-3.0** 发布（见 [LICENSE](LICENSE)）。项目直接使用或打包了以下第三方组件，其许可证与本项目兼容：

## 构建依赖（Gradle 依赖，打包进 APK）

| 组件 | 版本 | 许可证 | 用途 |
|---|---|---|---|
| `com.google.zxing:core` | 3.4.1 | Apache-2.0 | 离线生成手机扫码遥控二维码 |

Apache-2.0 全文：https://www.apache.org/licenses/LICENSE-2.0

## 运行环境与系统组件（未随 APK 打包）

| 组件 | 许可证 | 用途 |
|---|---|---|
| Android SDK / AndroidX 注解（编译期） | Apache-2.0 | Android 平台 API 与构建工具 |
| Android System WebView / Chromium | BSD-3-Clause 等开源许可 | 网页渲染与 HTML5 视频播放内核（由电视系统提供） |

## 说明

- 应用图标、界面设计、截图（`docs/screenshots/`）与全部业务代码由项目作者制作，随项目以 GPL-3.0 授权。
- 本项目未集成任何广告、统计、推送、遥测或云更新 SDK，也没有任何 `.so` 原生库。
- 若二次开发新增了依赖，请在此文件补充对应条目。