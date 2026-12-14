# 三个位置

给两位出发者比较到同一见面地点的直线距离。致敬早期同名 Android 应用，代码和图标从零实现。版本 0.1.0，Android 8.0 及以上。

## 用法

1. 按顺序轻点地图，设定 A 我的出发点、B 对方出发点、C 见面地点。也可先点下方任意一行再点地图。拖动浏览，双击或双指缩放。
2. 点「输入」可在离线城市列表中选取近似坐标，或直接填入 WGS84 纬度和经度。城市坐标仅供参考，具体地点请在街道图放大选取。请勿混用 GCJ-02 或 BD-09。
3. 三点齐全后自动显示总览，比较 A → C 和 B → C。此时直接轻点地图不会误改，先点要修改的行再重新选点。「清空」需要确认。
4. 可用 A (0, 0)、B (0, 3)、C (0, 1) 验收。应显示 111.20 公里和 222.39 公里。把 C 改为 (0, 0) 后应显示 0 米和 333.59 公里。

按平均地球半径 6371.0088 公里，用 Haversine 计算球面最短距离。图上虚线只表示配对关系。结果不含海拔、道路或交通信息。本版暂不计算中点、导航距离和出行耗时。

## 地图与隐私

默认使用离线世界概览，边界和城市位置来自 [Natural Earth](https://www.naturalearthdata.com/about/terms-of-use/)，数据属公共领域。比例尺较小，不适合街区级精确定位。地图采用 Web Mercator，纬度约限于 ±85.0511°。同一点的标记可能重叠，仍可从下方逐项修改。

点击「街道图」确认后才联网，使用 [© OpenStreetMap contributors](https://www.openstreetmap.org/copyright) 的标准瓦片。按[使用政策](https://operations.osmfoundation.org/policies/tiles/)仅请求当前视野，使用应用标识和 HTTP 缓存。公共服务无可用性保证，失败时可切回离线图。网络服务可从瓦片推断浏览区域并看到 IP。退出在线模式后在途请求可能完成，缓存可能保留。可从系统应用设置清除缓存。

只声明 INTERNET，不读取设备定位或通讯录，无账号、统计或 OSRM 请求。点位保留在当前界面及 Android 临时恢复状态，未实现长期历史。分享截图前请检查是否含真实地址。

## 云端开发

采用 Java、Android 原生 View 与 Canvas。此版本只依赖 SDK，适合在现有云机直接构建。计算层不引用 Android，可单独用 JVM 检查。未引入商业地图 SDK 或密钥。后续如需第三方依赖、模块化或 AAB，再评估迁移到 Gradle 与 Android Gradle Plugin。

在 Linux 云机准备 JDK 21、Python 3、zip、Android 命令行工具并按适用许可安装 SDK。用户验收只需安装 APK。

```bash
export ANDROID_HOME="$HOME/android"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
sdkmanager 'platforms;android-35' 'build-tools;35.0.0' platform-tools
mkdir -p build
set -o pipefail
bash build.sh 2>&1 | tee build/compile.log
```

脚本先执行 tests/GeoTest.java，再编译代码、转换 DEX、打包资源、对齐和验签。只使用本次命令成功生成的 build/three-locations.apk。assets/atlas.bin 已随仓库提供。如需更新，可用 python3 tools/atlas.py 重新生成，数据来源和校验见 [NOTICE.md](NOTICE.md)。

## JVM 界面测试

先构建 APK，在安装 Maven 3.9 的云机运行 `bash tests/jvm/run.sh`。脚本用 JUnit 4 和 Robolectric 4.14.1 在 JVM 中加载 Android 11 框架和编译后的资源，模拟触摸并用原生图形库将界面绘制到 build/jvm-*.png。这些截图没有系统栏，不能替代模拟器与真机验收。依赖来源为 Maven Central 和 Google Maven。已预取依赖时可通过 TEST_CP 传入以冒号分隔的 JAR 和 AAR 绝对路径，并传入 `-Drobolectric.dependency.dir=本地依赖目录 -Drobolectric.offline=true`。

## 模拟器与 UI 测试

在已授权使用 KVM 的 Linux 云机可执行以下命令。无加速时软件模拟耗时显著增加。测试只连接一台专用模拟器，避免收集个人设备日志。

```bash
sdkmanager emulator 'system-images;android-34;default;x86_64'
echo no | avdmanager create avd -n Three34 -k 'system-images;android-34;default;x86_64'
"$ANDROID_HOME/emulator/emulator" -avd Three34 -no-window -no-audio -no-snapshot -no-boot-anim &
adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 5; done
python3 -u tests/ui.py 2>&1 | tee build/ui.log
```

UI 测试安装 APK、冷启动、从 UI 层级读取地图边界、模拟三次点击、检查两条距离、改选 C 并确认两条距离变化、清空。截图及测试设备最后 2000 行日志保存在 build/。脚本失败时尝试保存 failure.png。构建或启动失败可能没有截图。实际通过项见 [验证记录](VERIFICATION.md)。

## GitHub 与发布

- main 用于稳定版本，开发在独立功能分支进行，合并前检查差异、构建日志和测试截图。开源前按 [发布清单](CONTRIBUTING.md) 审核。仓库可见性和许可由所有者决定。
- Actions 默认跳过。核实计算和存储都不会产生费用、运行器权限已获许可后，仓库管理员可将 Actions 变量 ANDROID_FREE_CI 设为 true。这个开关本身不控制账单。推送、PR 或默认分支上的手动运行均可触发。
- 在 Actions → Android → 对应运行 → Artifacts 下载 android- 开头的压缩包，保留 3 天。Skipped 不代表通过。禁止上传调试密钥和真实用户数据。
- 测试包采用临时调试签名。签名不同的包不能直接覆盖，卸载将清除本地数据。正式发布需通过真机验收并使用受保护的持久密钥重新签名。
