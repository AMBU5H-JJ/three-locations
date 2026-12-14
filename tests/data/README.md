# 测试用街区数据

四块相邻的矢量瓦片覆盖奥地利因斯布鲁克市中心。来源为 [MapLibre demotiles 的 OpenMapTiles 数据](https://github.com/maplibre/demotiles/tree/601ae60796ceceda2cbd2ed3d2ea92d17a84be4b/tiles-omt)，© OpenMapTiles，数据来自 [© OpenStreetMap contributors](https://www.openstreetmap.org/copyright)，按 ODbL 1.0 提供。仅将原文件按 z-x-y.pbf.gz 重命名并用 gzip -n 压缩，未编辑地物。文件只参与测试，不打包进 APK。

在仓库根目录可重复下载。

```bash
set -eo pipefail
for x in 8710 8711; do
    for y in 5744 5745; do
        curl -fsSL "https://raw.githubusercontent.com/maplibre/demotiles/601ae60796ceceda2cbd2ed3d2ea92d17a84be4b/tiles-omt/14/$x/$y.pbf" |
            gzip -n > "tests/data/14-$x-$y.pbf.gz"
    done
done
```
