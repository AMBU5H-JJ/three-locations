# 地图来源

城市参考点来自 [Natural Earth](https://www.naturalearthdata.com/) 公共领域数据。tools/cities.py 从 [城市 GeoJSON](https://github.com/nvkelso/natural-earth-vector/blob/master/geojson/ne_10m_populated_places.geojson) 提取城市名称、美国城市原名和参考坐标，仅用于本机城市检索。未包含国家边界或底图几何。上游 master 可能变化，脚本支持指定单个本地源文件路径。

本次构建输入与输出的 SHA-256 如下。

```
9b8e3de09048ef00dfc70357dbb9fa324493f214b5e0ae4daf1aa79a8d10116b  ne_10m_populated_places.geojson
e90f89eee47a71281702f11a0fd253cf240541098766ad26a776c5caf15cf390  assets/cities.bin
```

高清矢量底图由 [OpenFreeMap](https://openfreemap.org/) 提供，© [OpenMapTiles](https://openmaptiles.org/)。矢量底图、标准街道图和本机匹配的矢量地点标注来自 [© OpenStreetMap contributors](https://www.openstreetmap.org/copyright)，数据受 ODbL 约束。APK 不打包街道瓦片。地图来源条款不授予应用源代码许可。

界面测试所用的 MapLibre 示例瓦片来源、许可和复现命令见 [测试数据说明](tests/data/README.md)。应用使用自行实现的 Android Canvas 渲染器，未打包 MapLibre SDK。


## 服务使用边界

- [OpenFreeMap 署名要求](https://github.com/hyperknot/openfreemap#attribution)与 [OSM 图片瓦片政策](https://operations.osmfoundation.org/policies/tiles/)要求保留地图署名。底图常显来源，图层菜单提供许可链接。OSM 图片瓦片使用 HTTPS、应用 User-Agent 和 Android HTTP 缓存，根据当前视口按需请求，不为搜索批量预取。
- [Nominatim 公共接口政策](https://operations.osmfoundation.org/policies/nominatim/)按所有用户汇总流量。此修复分支不使用该接口，也没有替代远端搜索地址或远程配置服务。矢量图与标准图可在图层菜单切换，标准图模式只查本机城市索引。旧包如需停止请求，先停止使用旧版在线搜索，安装修复版。没有远程停用历史安装包的渠道。
- 发布时再次复核政策与目标地区要求。新增在线搜索前须获所有者授权，明确数据接收方、服务限额、停用和切换机制。若有全应用限额，应使用模拟服务验证多客户端汇总控制、失败关闭和切换，禁止压测公共端点。

## 推荐与道路车程

- 「推荐」经确认可请求中间区域的 OpenFreeMap 矢量瓦片，仅查当前推荐批次，地点数据来自 © OpenStreetMap contributors 和 OpenMapTiles。与手动搜索分开，不访问公共 Nominatim。
- 驾驶距离和时间使用 [OSRM](https://project-osrm.org/) 演示服务及 OpenStreetMap 路网。经确认才向 `https://router.project-osrm.org/table/v1/driving/` 提交两起点和一个或多个终点，使用 [Table API](https://project-osrm.org/docs/v5.24.0/api/#table-service) 同时查询两个方向的出发点到各终点的距离和时长。无实时路况，实际起终点会匹配到路网，可能与场所入口有偏差。
- 不发送地点名称、搜索词或额外设备坐标。应用关闭请求缓存、禁止重定向，不记录带坐标的 URL。演示服务可接收 IP 和请求内容。查询仅用于小规模验收，单进程请求间隔至少 1.1 秒，未进行跨设备统一配额管理。扩大分发前复核 [OSRM 演示服务政策](https://github.com/Project-OSRM/osrm-backend/wiki/Demo-server) 及地区可用性。
