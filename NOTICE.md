# 地图来源

离线数据由 [Natural Earth](https://www.naturalearthdata.com/) 制作，按公共领域条款使用。tools/atlas.py 读取 [Natural Earth Vector](https://github.com/nvkelso/natural-earth-vector) 的 GeoJSON，提取国家面外环和城市点，按人口降序保存名称及坐标。边界经过简化，仅供概览。名称有缺失时回退到原数据名称。

本次构建输入与输出的 SHA-256 如下。上游 master 可能变化，脚本也可接收两个本地源文件路径作为参数。

```
6866c877d39cba9c357620878839b336d569f8c662d3cfab4cb1dbe2d39c977f  ne_110m_admin_0_countries.geojson
9b8e3de09048ef00dfc70357dbb9fa324493f214b5e0ae4daf1aa79a8d10116b  ne_10m_populated_places.geojson
c2a859ccb06b582dece9ec6f6cd4748238af02fde7fafe4fa20149c90f28677d  assets/atlas.bin
```

高清矢量底图由 [OpenFreeMap](https://openfreemap.org/) 提供，© [OpenMapTiles](https://openmaptiles.org/)。矢量底图、标准街道图和地点搜索数据来自 [© OpenStreetMap contributors](https://www.openstreetmap.org/copyright)，数据受 ODbL 约束。APK 不打包街道瓦片。地图来源条款不授予应用源代码许可。

界面测试所用的 MapLibre 示例瓦片来源、许可和复现命令见 [测试数据说明](tests/data/README.md)。应用使用自行实现的 Android Canvas 渲染器，未打包 MapLibre SDK。
