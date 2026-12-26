# Android 真机测试与自动截图

使用与正式版并存的调试包 `com.app.market.dotdebug`。构建需要工程所用的 JDK / Android SDK；在 Windows 下用 `gradlew.bat` 运行同样的参数：

    ./gradlew :app:android:assembleDebug -Pappmarket.sideBySideDebug=true

在解锁的安卓手机上开启 USB 调试并确认这台电脑的 ADB 授权。用 `adb devices` 确认设备在线；多台设备时指定 `--serial`。下面的命令不会安装或更新正式版：

    python scripts/android/android_smoke.py --serial YOUR_SERIAL --apk path/to/isolated-debug.apk

省略 `--apk` 则只启动已安装调试版并截图。需要安装预构建包时，脚本要求 Android Build Tools 的 `aapt`，并在安装前检查包名。`adb`、`aapt` 不在 PATH 时可分别传 `--adb`、`--aapt`。

## 带检查的整套截图

自动导航需要 Windows PowerShell、Windows OCR（安装简体中文语言支持）及中文应用界面。测试途中不要切换前台；若设备锁屏、弹出系统提示或目标界面没有出现，先处理提示，再重试：

    python scripts/android/android_workflow.py --serial YOUR_SERIAL --scenario all

可单跑 `tabs`、`search` 或 `update-check`。整套会打开五个 Tab、搜索 VLC 并检查详情页、触发一次更新检查并验证结束；不会下载或安装任何更新。在线结果和布局依赖当前来源与设备，判断不到预期界面时返回失败而非生成虚假通过记录。

产物默认在仓库内的 `artifacts/android-smoke/<运行时间>/`，包括编号 PNG 和 `result.json`；也可用 `--out` 指定新目录。Git 忽略默认路径。如需选图用于文档或网站，先检查是否显示设备或个人信息，再挑选对应编号截图；脚本不会改写 README 或发布图片。
