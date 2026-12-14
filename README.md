![三个位置 · Three Locations](artwork/banner.png)

<p align="center">
  <strong>简体中文</strong> · <a href="README.en.md" lang="en">English</a>
</p>

# 三个位置

**约在这家店，谁离得更远？** 在地图上标出两个人的出发点和一家候选店铺，就能并排比较两段直线距离。换一家店，只需移动见面点。

`Android 8.0+` · `v0.3.1` · `Java` · [构建 APK](#构建-apk) · [验证记录](VERIFICATION.md)

## 选三个点

| 位置 | 怎么选 |
| --- | --- |
| `A` 我的出发点 | 启动时可允许大致或精确定位。定位成功后，地图会移到你所在的区域。也可以手动选点，或点「定位」重试。 |
| `B` 对方出发点 | 点这一行，再点地图。也可以点「搜索」，输入地名或地址。 |
| `C` 见面地点 | 搜索城市和店名，例如「北京 全聚德」。对照名称、地址和距离，选中想去的分店。 |

三点选齐后，地图会自动缩放，显示 **A → C** 和 **B → C**。要换一个点，先点对应行，再点地图。知道 WGS84 坐标时，可在搜索框下点「用经纬度」。「清空」会先请你确认。

搜索结果按离设备的距离排序，未定位时改用地图中心。结果只包含服务返回的候选地点，可能漏掉附近的分店。

地图上的虚线只连接出发点和见面点。应用用 Haversine 公式计算球面最短距离，取地球平均半径 6371.0088 公里。计算不考虑海拔、道路或交通，也不提供中点、导航路线或出行时间。

<details>
<summary>用一组坐标验证距离</summary>

固定 A (0, 0) 和 B (0, 3)，依次输入下面两个 C 点。坐标顺序为纬度、经度。

| C | A → C | B → C |
| --- | ---: | ---: |
| (0, 1) | 111.20 公里 | 222.39 公里 |
| (0, 0) | 0 米 | 333.59 公里 |

</details>

## 高清地图

点击顶部的「矢量图 ▾」或「标准图 ▾」可以更换底图，保留三点与计算结果。旧版选择过离线概览的用户会切换为在线矢量图。两种底图都需要网络才能获取未缓存的地图。

| 图层 | 适用场景 |
| --- | --- |
| 高清矢量图 | 默认。用 [OpenFreeMap](https://openfreemap.org/) 的 OpenMapTiles 数据，在手机上绘制街道、建筑、水系、绿地、路名与部分商家。数据里有中文名称时优先显示中文。 |
| 标准街道图 | 保留旧版 OpenStreetMap 图片瓦片，矢量服务不通时可手动切换。 |

可拖动地图、双指缩放、双击放大，或使用 + 和 −。矢量图最高可放大到 22 级。超过数据源的最高级别（最多取 14 级）时，继续按屏幕分辨率重绘现有几何和文字，不会显示更多道路细节。

数据加载失败时会显示提示，约一分钟后可自动重试，也可点图层重新选择。公共服务不保证全球连通性，尤其需要在北美和中国大陆分别做网络与覆盖测试。

## 地图与隐私

**设备定位**　应用只声明联网、前台大致和精确位置权限。尝试从系统定位服务取得一次位置，可以使用最近 30 秒的位置，最长等待 20 秒。取得结果、切换到后台或开始手动选点后停止监听。没有后台定位或长期位置历史。当前点位和设备位置可能进入 Android 临时界面恢复状态。分享截图前检查是否含私人信息。

**地图请求**　高清图从 [OpenFreeMap 目录](https://tiles.openfreemap.org/planet) 读取瓦片模板。标准图使用 [© OpenStreetMap contributors](https://www.openstreetmap.org/copyright) 的图片瓦片，按[瓦片政策](https://operations.osmfoundation.org/policies/tiles/)配置应用标识和 HTTP 缓存。在线底图提供方可看到 IP 和当前可见瓦片范围，包括定位后显示的区域。切换图层后已有请求可能完成，HTTP 缓存可能保留。详见 [NOTICE.md](NOTICE.md)。

**地点搜索**　点击「搜索」或使用键盘提交时， [Nominatim](https://nominatim.org/release-docs/latest/api/Search/) 会收到关键词并看到你的 IP 地址。应用不会随搜索提交设备坐标。不要输入敏感信息。使用内存缓存和每进程至少 1.1 秒的请求间隔，不做联网自动补全。公开发行前需按[服务政策](https://operations.osmfoundation.org/policies/nominatim/)评估全应用限流、切换服务和自托管。当前公共接口适用于小规模验收，无法保证连通性、收录或搜索准确率。

中文搜索词会按原文提交，服务优先返回中文名称，但不会自动翻译所有地点。美国景点、商店或餐馆若搜不到中文名，可用英文原名加城市，例如 Times Square, New York。没有在线结果或查询失败时，可从内置城市索引匹配「纽约」「美国洛杉矶」「旧金山」「三藩市」等。城市参考点来自 Natural Earth，只代表城市的大致位置，不能代替具体地址。应用不再包含全球离线底图。地图采用 Web Mercator，纬度约限于 ±85.0511°。

## 构建 APK

本项目致敬早期同名 Android 应用，代码与图标独立实现。

应用使用 Java、Android 原生 View 和 Canvas。`VectorTile` 解析 MVT，`StreetStyle` 处理缩放绘制和标注避让，`Tiles` 负责请求、缓存和失败重试。距离计算可以在 JVM 上独立测试。构建应用只需要 Android SDK，无需商业地图 SDK 或 API 密钥。

在 Linux 上准备 JDK 21、Python 3、zip、Android 命令行工具并按适用许可安装 SDK。用户验收只需安装 APK。

```bash
export ANDROID_HOME="$HOME/android"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
sdkmanager 'platforms;android-35' 'build-tools;35.0.0' platform-tools
mkdir -p build
set -o pipefail
bash build.sh
```

脚本先执行 `tests/GeoTest.java`，再编译代码、转换 DEX、打包资源、对齐和验签。只使用本次命令成功生成的 `build/three-locations.apk`。`assets/cities.bin` 已随仓库提供。如需更新，可用 `python3 tools/cities.py` 重新生成，数据来源和校验见 [NOTICE.md](NOTICE.md)。

## JVM 界面测试

先构建 APK，在安装 Maven 3.9 的云机运行 `bash tests/jvm/run.sh`。脚本用 JUnit 4 和 Robolectric 4.14.1 在 JVM 中加载 Android 11 框架和编译后的资源，模拟触摸并用原生图形库将界面绘制到 `build/jvm-*.png`。矢量测试使用 [MapLibre 的真实示例瓦片](tests/data/README.md) 替代远程请求，覆盖拼接、缩放、三点标记和图层切换。这些截图没有系统栏，不能替代模拟器与真机验收。

依赖来源为 Maven Central 和 Google Maven。已预取依赖时可通过 `TEST_CP` 传入以冒号分隔的 JAR 和 AAR 绝对路径，并传入 `-Drobolectric.dependency.dir=本地依赖目录 -Drobolectric.offline=true`。

## 模拟器与 UI 测试

在已授权使用 KVM 的 Linux 云机可执行以下命令。无加速时软件模拟耗时显著增加。只连接一台干净的专用模拟器。脚本通过 adb -e 选择模拟器，并在安装前检查模拟器属性。

```bash
sdkmanager emulator 'system-images;android-34;default;x86_64'
echo no | avdmanager create avd -n Three34 -k 'system-images;android-34;default;x86_64'
"$ANDROID_HOME/emulator/emulator" -avd Three34 -no-window -no-audio -no-snapshot -no-boot-anim &
adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 5; done
python3 -u tests/ui.py
```

UI 测试安装 APK、冷启动、从 UI 层级读取地图边界、模拟三次点击、检查两条距离、改选 C 并确认两条距离变化、清空。成功和失败均不抓取设备日志或全屏截图，不输出设备返回值。UI 层级仅在模拟器临时文件与内存中处理，读取后立即尝试清理。实际通过项见 [验证记录](VERIFICATION.md)。

## GitHub 与发布

- `main` 用于稳定版本，开发在独立功能分支进行，合并前检查差异、构建日志和测试截图。发布前按 [发布清单](CONTRIBUTING.md) 审核。仓库可见性和许可由所有者决定。
- Actions 默认跳过。核实计算和存储都不会产生费用、运行器权限已获许可后，仓库管理员可将 Actions 变量 `ANDROID_FREE_CI` 设为 `true`。这个开关本身不控制账单。推送、PR 或默认分支上的手动运行均可触发。
- 在 Actions → Android → 对应运行 → Artifacts 下载 `android-` 开头的压缩包，保留 3 天。Skipped 不代表通过。禁止上传调试密钥和真实用户数据。
- 下载包中的 `run.log` 只含阶段结果与已构建 APK 的 SHA-256。构建通过才附调试 APK，JVM 测试也通过才附 9 张固定测试场景的应用视图截图。模拟器失败时仍可下载此前成功阶段的结果。运行 `python3 -m unittest discover -s tests` 检查产物边界。
- 测试包采用临时调试签名。签名不同的包不能直接覆盖，卸载将清除本地数据。正式发布需通过真机验收并使用受保护的持久密钥重新签名。

## Phosphor 图稿

[完整图标](artwork/phosphor-full.png) · [放大图标](artwork/phosphor-close.png) · [仓库横幅](artwork/banner.png) · [分享预览图](artwork/social-preview.png)
