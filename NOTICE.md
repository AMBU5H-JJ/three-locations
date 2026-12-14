# 地图来源

城市参考点来自 [Natural Earth](https://www.naturalearthdata.com/) 公共领域数据。tools/cities.py 从 [城市 GeoJSON](https://github.com/nvkelso/natural-earth-vector/blob/master/geojson/ne_10m_populated_places.geojson) 提取城市名称、美国城市原名和参考坐标，仅用于搜索回退。未包含国家边界或底图几何。上游 master 可能变化，脚本支持指定单个本地源文件路径。

本次构建输入与输出的 SHA-256 如下。

```
9b8e3de09048ef00dfc70357dbb9fa324493f214b5e0ae4daf1aa79a8d10116b  ne_10m_populated_places.geojson
e90f89eee47a71281702f11a0fd253cf240541098766ad26a776c5caf15cf390  assets/cities.bin
```

高清矢量底图由 [OpenFreeMap](https://openfreemap.org/) 提供，© [OpenMapTiles](https://openmaptiles.org/)。矢量底图、标准街道图和地点搜索数据来自 [© OpenStreetMap contributors](https://www.openstreetmap.org/copyright)，数据受 ODbL 约束。APK 不打包街道瓦片。地图来源条款不授予应用源代码许可。

界面测试所用的 MapLibre 示例瓦片来源、许可和复现命令见 [测试数据说明](tests/data/README.md)。应用使用自行实现的 Android Canvas 渲染器，未打包 MapLibre SDK。
