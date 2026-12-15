![Three Locations · 三个位置](artwork/banner.png)

<p align="center">
  <a href="README.md" lang="zh-CN">简体中文</a> · <strong>English</strong>
</p>

# Three Locations

**Which of you is farther from the café?** Mark two starting points and a meeting place on the map to compare straight-line distances or estimated drives. To try another café, move just the meeting point.

`Android 8.0+` · `v0.3.1` · `Java` · [Build the APK](#build-the-apk) · [Verification notes in Chinese](VERIFICATION.md)

## Pick three points

The app interface is in Chinese. The labels below match the controls on screen.

| Point | How to set it |
| --- | --- |
| `A` Your starting point · 我的出发点 | Allow approximate or precise location at startup to center the map and set A. You can also pick a point manually or tap **定位** to retry. |
| `B` Their starting point · 对方出发点 | Tap the row, then tap the map. Or tap **搜索** to search for a city or a loaded place name. |
| `C` Meeting place · 见面地点 | Zoom into the neighborhood on the vector map. Search by business name and verify the marker and distance. |

Once all three points are set, the map fits them on screen and shows **A → C** and **B → C**. To move a point, tap its row and then tap the map. To enter WGS84 coordinates, tap **用经纬度** in the search dialog. **清空** asks for confirmation before clearing all three points.

Results are sorted by distance from your device or, if its location is unknown, from the map center. Up to 15 results are shown. A label may not mark the exact entrance.

## Trip modes and suggestions

**Straight line** uses Haversine distances on a sphere of radius 6,371.0088 km. **Driving** hides the dashed lines. With A, B and C set, tap **Check drive** and confirm to see road distances and estimated minutes for both drivers. OSRM estimates exclude live traffic. There are no turn-by-turn directions.

After selecting A and B, tap **Suggest** on row C. Confirm to find named leisure venues such as cinemas, karaoke, arcades, bowling and theaters. Tap the gap label for details. The first pick is the top result, then repeated taps shuffle the remaining options before starting a new cycle. **Undo** restores the previous C, viewport and drive estimates for up to 20 steps. Mode changes, manual edits, clearing or recreating the screen end the session.

The app searches up to four level-14 OpenFreeMap vector tiles near the spherical midpoint, limited to 40% of the distance between starts with a 1.2–4 km radius. Coverage and opening hours are not guaranteed. Each gap is the absolute difference divided by the sum, or zero if both values are zero. Driving compares up to 12 candidates using estimated time (50%), road distance (30%) and straight-line distance (20%). Straight mode only uses direct distance. A gap of at most 20% qualifies. Ranking balances the gap (80%) with extra combined cost (20%). Shuffle includes up to six options. Out-of-range alternatives require separate consent.

OpenFreeMap sees the midpoint tile area and IP. After confirmation the OSRM demo receives both starts and C or the candidate coordinates, and sees the IP. Shuffle and undo reuse route results. Map changes may load new tiles. Network failure leaves C unchanged.

<details>
<summary>Check the distances with sample coordinates</summary>

Keep A at (0, 0) and B at (0, 3). Try each value of C below, entering latitude first and longitude second.

| C | A → C | B → C |
| --- | ---: | ---: |
| (0, 1) | 111.20 km | 222.39 km |
| (0, 0) | 0 m | 333.59 km |

</details>

## Map layers

Tap **矢量图 ▾** or **标准图 ▾** at the top to switch layers without losing your points or distances. Both layers need a connection to fetch uncached tiles. Users who previously selected the offline overview now start on the online vector map.

| Layer | When to use it |
| --- | --- |
| **高清矢量图** · Vector (default) | The app draws roads, buildings, water, parks, street names and selected businesses on your device using OpenMapTiles data from [OpenFreeMap](https://openfreemap.org/). It prefers Chinese labels when available. |
| **标准街道图** · Standard | Switch to OpenStreetMap raster tiles if the vector service is unavailable. |

Drag to pan. Pinch, double-tap or use **+** and **−** to zoom. The vector map supports zoom level 22. Beyond the source tile limit (at most level 14), the app redraws existing shapes and labels at screen resolution. Zooming in further adds no new road data.

If loading fails, the app shows a message and can retry after about a minute. You can also reselect the layer. Public services vary by region. Test connectivity and coverage separately in North America and mainland China.

## Maps and privacy

**Device location.** The app requests internet access and approximate or precise foreground location. It asks Android for one fix, accepts a location up to 30 seconds old and waits up to 20 seconds. It stops listening when it gets a fix, moves to the background or you begin choosing points manually. It does not track you in the background or keep a long-term location history. Android may temporarily save selected points and device location to restore the screen. Check screenshots for private details before sharing.

**Map requests.** The vector layer reads tile templates from the [OpenFreeMap catalog](https://tiles.openfreemap.org/planet). The standard layer uses raster tiles from [© OpenStreetMap contributors](https://www.openstreetmap.org/copyright) with an app identifier and HTTP caching under the [tile policy](https://operations.osmfoundation.org/policies/tiles/). Providers can see your IP address and the requested map area, including the area around a location fix. Pending requests may finish after a layer change, and cached tiles may remain. See [map credits](NOTICE.md).

**Manual search.** A button or keyboard submission matches cities and place names from already loaded vector tiles on the device. No search terms or device coordinates are sent for lookup. Searching triggers no tile downloads. Moving the map or selecting a result can still load tiles. The raster layer supports city lookup only. The layer menu includes map credits and license links.

Try 纽约, 美国洛杉矶, 旧金山 or 三藩市 for cities. For a business, zoom into the neighborhood first, wait for tiles to load and type its map name. Coverage depends on tile labels. There is no automatic translation, global address lookup or offline world map. Natural Earth city points are approximate. Web Mercator limits latitude to about ±85.0511°.

Older builds contacted public Nominatim directly. Its [policy](https://operations.osmfoundation.org/policies/nominatim/) limits aggregate traffic across all users to one request per second and requires service switching on request. This branch removes the endpoint entirely, including fallback requests. Previously installed binaries are unaffected.

## Build the APK

This project pays tribute to an earlier Android app of the same name. The code and icon were created independently.

The app uses Java, Android Views and Canvas. `VectorTile` decodes MVT data, `StreetStyle` handles zoom-dependent rendering and label collisions, and `Tiles` handles downloads, caching and retries. Distance calculations run on a plain JVM. The app builds with the Android SDK alone, without a commercial map SDK or API keys.

On Linux, install JDK 21, Python 3, zip and the Android command-line tools. Review the relevant SDK licenses. If you only want to try an existing APK, you can skip the build.

```bash
export ANDROID_HOME="$HOME/android"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
sdkmanager 'platforms;android-35' 'build-tools;35.0.0' platform-tools
mkdir -p build
set -o pipefail
bash build.sh
```

The script runs `tests/GeoTest.java`, compiles Java, converts classes to DEX, packages resources, aligns the APK and verifies its signature. Only use `build/three-locations.apk` after a successful build. The repository includes `assets/cities.bin`. Run `python3 tools/cities.py` to rebuild it. See [NOTICE.md](NOTICE.md) for the source and checksums.

## JVM interface tests

Build the APK first. With Maven 3.9 installed, run `bash tests/jvm/run.sh`. JUnit 4 and Robolectric 4.14.1 load the Android 11 framework and compiled resources on the JVM. The tests simulate touches and render screenshots with native graphics to `build/jvm-*.png`. Vector tests use [MapLibre sample tiles](tests/data/README.md) in place of network requests to check seams, zoom, marker placement and layer switching. These screenshots exclude system bars. Also test on an emulator and a physical device.

Dependencies come from Maven Central and Google Maven. For a prepopulated cache, set `TEST_CP` to a colon-separated list of absolute JAR and AAR paths and pass `-Drobolectric.dependency.dir=/path/to/dependencies -Drobolectric.offline=true` to the script.

## Emulator and UI tests

On Linux, use KVM where authorized. Software emulation is considerably slower. Connect one clean dedicated emulator. The test uses adb -e and checks the emulator property before installing.

```bash
sdkmanager emulator 'system-images;android-34;default;x86_64'
echo no | avdmanager create avd -n Three34 -k 'system-images;android-34;default;x86_64'
"$ANDROID_HOME/emulator/emulator" -avd Three34 -no-window -no-audio -no-snapshot -no-boot-anim &
adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 5; done
python3 -u tests/ui.py
```

The UI test installs and cold-starts the APK, finds the map bounds in the UI hierarchy, taps three points and checks the distances. It moves C, checks that both values change and clears the points. Neither success nor failure collects device logs or full-screen images. Device output stays out of the console. The test removes the temporary emulator hierarchy file in a cleanup block. See the [verification record](VERIFICATION.md) for completed checks.

## GitHub and releases

- Keep stable code on `main`. Develop on feature branches and review diffs, build logs and test screenshots before merging. Follow the [release checklist](CONTRIBUTING.md). The owner decides repository visibility and licensing.
- The Android workflow skips its job by default. After verifying runner permissions and checking that compute and storage will incur no charges, an administrator can set the Actions variable `ANDROID_FREE_CI` to `true`. The variable does not cap costs. Pushes, pull requests and manual runs from the default branch can trigger the workflow.
- In **Actions → Android**, select a run and download the archive beginning with `android-` under **Artifacts**. Artifacts expire after three days. A skipped job provides no test result. Never upload debug keys or real user data.
- The archive contains a fixed-format `run.log` with step outcomes and the debug APK SHA-256 when built. A successful build adds the APK. Passing JVM tests add eleven app-only screenshots from fixed fixtures. Emulator failures retain earlier successful outputs. Run `python3 -m unittest discover -s tests` to check artifact privacy.
- Test APKs use a temporary debug signature. Android blocks updates signed with a different key. Uninstalling clears local data. Before release, test on physical devices and sign with a protected, persistent release key.

## Phosphor artwork

[Full icon](artwork/phosphor-full.png) · [Close-up](artwork/phosphor-close.png) · [Repository banner](artwork/banner.png) · [Social preview](artwork/social-preview.png)
