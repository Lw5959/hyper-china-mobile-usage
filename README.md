# 澎湃 SIM 卡余量查询

在澎湃控制中心的「移动数据」卡片显示剩余通用流量和话费余额。中国移动、中国电信和中国联通支持运营商查询，中国广电支持手动配置。

[下载模块 ZIP](https://github.com/Lw5959/hyper-china-mobile-usage/releases/latest)

## 安装

支持 KernelSU 和 Magisk。自动读取需要对应的运营商 App，控制中心显示需要 Vector 或 LSPosed。中国移动路径已在 REDMI K90 Pro Max（`OS4.0.6.0.XPMCNXM`，KernelSU + Vector）和 Xiaomi 15S Pro（`OS4.0.5.0.XODCNXM`，KernelSU + LSPosed）验证。

1. 在 KernelSU 或 Magisk 的模块页面选择发布附件中的模块 ZIP。Magisk 使用 LSPosed 时先启用 Zygisk。确认 Vector 或 LSPosed 已启用「澎湃 SIM 卡余量查询」，作用域勾选「手机管家」，然后重启。
2. 确认无障碍服务「澎湃 SIM 卡余量查询」已连接。登录运营商 App，从首页打开流量和话费查询页。
3. 下拉控制中心，打开「移动数据」。手机管家设为「每月固定流量」时，会用查询结果校正套餐，再按这张卡的系统用量扣减。联通通用流量已超额时，直接显示剩余 0。

在配套应用选中 SIM 卡，点「手动配置流量」或「手动设置话费」。总额、已用、剩余各自可选 MB、GB 或 TB，填写任意两项即可算出第三项。手动额度固定显示，开启「控制中心同步」后也会显示在「移动数据」。移动、电信和联通可以分别恢复自动读取。广电卡可直接配置，无需安装营业厅 App。

读取服务可在「辅助功能 → 已下载的应用 → 澎湃 SIM 卡余量查询」手动开关。查询结果保存在本机。隐藏图标后，通过模块的「操作」打开配套应用。Magisk 的模块「操作」从 v28.0 开始提供。

读取失败时，复现后点配套应用底部的「导出读取日志」，将保存在「下载」的文本发给维护者。

## 构建

JDK 17 或更高版本、Android SDK Platform 36、Build Tools 37.0.0。

```sh
export ANDROID_SDK_ROOT=/path/to/android-sdk
./scripts/test.sh
./scripts/build.sh
```

模块 ZIP 在 `dist/`。已有 Xposed API 82 JAR 时，可用 `XPOSED_API_JAR` 指定路径。

## 许可证

[MIT](LICENSE)
