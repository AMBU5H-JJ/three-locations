![三个位置 · Three Locations](artwork/banner.png)

<p align="center">
  <strong>简体中文</strong> · <a href="README.en.md" lang="en">English</a>
</p>

# 三个位置

**约在这家店，谁离得更远？** 在地图上标出两个人的出发点和一家候选店铺，就能并排比较两段直线距离，或查看道路距离和预计驾驶时间。换一家店，只需移动见面点。

`Android 8.0+` · `v0.3.1` · `Java` · [构建 APK](#构建-apk) · [验证记录](VERIFICATION.md)

## 选三个点

| 位置 | 怎么选 |
| --- | --- |
| `A` 我的出发点 | 启动时可允许大致或精确定位。定位成功后，地图会移到你所在的区域。也可以手动选点，或点「定位」重试。 |
| `B` 对方出发点 | 点这一行，再点地图。也可以点「搜索」，输入城市或已加载的店名。 |
| `C` 见面地点 | 放大目标街区的矢量图，再单独搜索店名。按标注位置和距离选择分店。 |

三点选齐后，地图会自动缩放，显示 **A → C** 和 **B → C**。要换一个点，先点对应行，再点地图。知道 WGS84 坐标时，可在搜索框下点「用经纬度」。「清空」会先请你确认。

搜索结果按离设备的距离排序，未定位时改用地图中心。最多显示 15 条。标注点可能偏离实际入口，请核对地图。

## 距离、车程与 C 点推荐

- **直线距离** 为默认模式。虚线连接两人和 C，按 Haversine 公式及地球平均半径 6371.0088 公里计算球面最短距离。
- **实际车程** 保留三点并隐藏虚线。选齐三点后点「查车程」，确认后查看双方到 C 的道路距离和预计驾驶分钟数。使用 OSRM 驾车路网估算，不含实时交通，不提供逐向导航。修改位置会清掉旧结果。
- **推荐** 只需先选 A、B。点 C 行的「推荐」并确认，应用从中间区域挑选影院、KTV、游戏厅、保龄球馆、剧院等场所，自动设置 C。点场所类别和差距可查看推荐规则。再次点推荐会在剩余候选中随机换一个，用完后重新洗牌，尽量避免连续重复。只有一个时会提示。
- **撤销** 恢复上一个 C、地图视野和已查到的车程，可连续回退最多 20 步。原来未选 C 时可恢复为空。切换模式、手动改点、清空或重建页面后结束本轮，候选和撤销记录不写入磁盘。

### 推荐范围与隐私

初选取 A、B 的球面中间区域。先查看 OpenFreeMap 最多四块相邻的 14 级矢量瓦片，再按两点间距的 40% 限制候选距中点的距离，半径最小 1.2 公里、最大 4 公里。候选只来自实际读到且有名称和类别的标注，无法保证覆盖整个半径、营业状态或可停车性。

每项差距按两人差值的绝对值除以合计计算，两者都为零时差距为零。直线模式只看直线距离。车程模式从最多 12 个初选地点中排除有一方无法到达的场所，按预计时间 50%、道路距离 30%、直线距离 20% 合成差距。差距不超过 20% 才入选。排序时差距占 80%，相对各项最短合计值的额外成本占 20%。第一轮取排名靠前的最多六个，先给最佳结果。没有达标场所时需再次确认才可使用最多三个备选。无数据或查询失败保留原 C。

推荐按需加载中间区域地图，OpenFreeMap 可看到请求范围和 IP。车程查询前另有明确提示，确认后向 OSRM 演示服务发送 A、B 和 C 或候选点的坐标，服务方可看到 IP。整批只查一次，洗牌和撤销无需重查车程，地图视野变化仍可能加载底图。两种服务都可能不可用，详见[服务说明](NOTICE.md)。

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

**手动搜索**　点击搜索或用键盘提交后，应用只在本机匹配内置城市及当前矢量图已加载瓦片中的地点标注。搜索不发送关键词、设备位置，也不额外下载瓦片。移动地图或选中结果后，底图仍按可见范围联网。标准图只能查城市。图层菜单的「地图来源与许可」提供署名和许可链接。

中文可查「纽约」「美国洛杉矶」「旧金山」「三藩市」等城市。查美国店铺时，先把矢量图移到目标街区并放大，等待加载后单独输入地图所用名称。只匹配标注名称，不自动翻译，不能全网查地址、查未加载地区或保证找到所有店铺。Natural Earth 城市参考点只代表大致位置。应用不包含全球离线底图，Web Mercator 纬度约限于 ±85.0511°。

旧包曾直连公共 Nominatim。按[服务政策](https://operations.osmfoundation.org/policies/nominatim/)，所有用户合计每秒最多一次请求，且须能按要求切换服务。当前分支已移除该端点，不会在本机检索失败时重新启用。旧安装包不会自动改变。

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
- 下载包中的 `run.log` 只含阶段结果与已构建 APK 的 SHA-256。构建通过才附调试 APK，JVM 测试也通过才附 11 张固定测试场景的应用视图截图。模拟器失败时仍可下载此前成功阶段的结果。运行 `python3 -m unittest discover -s tests` 检查产物边界。
- 测试包采用临时调试签名。签名不同的包不能直接覆盖，卸载将清除本地数据。正式发布需通过真机验收并使用受保护的持久密钥重新签名。

## Phosphor 图稿

[完整图标](artwork/phosphor-full.png) · [放大图标](artwork/phosphor-close.png) · [仓库横幅](artwork/banner.png) · [分享预览图](artwork/social-preview.png)
