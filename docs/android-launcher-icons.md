# Android 自定义应用图标（本地调试）

在 AppMarket 的「设置 → 主题 → 应用图标」里选择网格预设。开启「显示角标」只添加底部 **Market** 弧带，不会放大或移动原图；点「确定」才切换，取消保留当前图标。独立的 App Store 预设不会增加更新来源，也不改变应用名称或创建第二个快捷方式。

调试专用。默认构建和正式发布都使用原版入口，不携带第三方图标。系统 Toast 仍按 Android 规则显示应用包图标。

## 本地制作预设包

输入放进 Git 忽略的 `local-launcher-icons/`，可只放一个预设。使用自己有权使用的透明正方形 PNG，建议 256×256 至 1024×1024。SVG 先用本地绘图工具导出同尺寸 PNG，保留比例。文件名可用：

    xiaomi.png vivo.png oppo.png samsung.png honor.png huawei.png
    taptap.png google.png coolapk.png appchina.png tencent.png fdroid.png
    aptoide.png github.png lsposed.png appstore.png

原图用于不带底标的入口；带底标生成 256×256 PNG。开屏使用独立 768×768 容器，图标在中心占 306×306，四周透明，避免系统裁掉圆角和底标。

需要 Python、Pillow 和 DejaVu Sans Bold 字体。先生成新目录，再用两个开关构建：

    python scripts/android/prepare_launcher_icon_pack.py --input local-launcher-icons --output local-launcher-icons/generated
    ./gradlew :app:android:assembleDebug -Pappmarket.sideBySideDebug=true -Pappmarket.launcherIconPack=local-launcher-icons/generated

Windows 可用 `gradlew.bat`。生成目录必须不存在；换素材时指定新目录。只有显式传入本地包且启用并排调试包名，才会添加额外入口。不要将第三方图标、生成包、真实截图或 APK 提交至公开仓库。

## 验证

1. 确认只更新 `com.app.market.dotdebug`，正式版 `com.app.market` 保持安装。
2. 打开抽屉切换底标，比较主图尺寸和位置；取消不会换入口。
3. 确认预设后冷启动一次，检查圆角和 Market 文字没有裁切。
4. 检查默认和 release 清单没有预设入口；不把系统 Toast 当成切换失败。
