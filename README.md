# three-locations 云端构建与验收

当前应用是工程验证样例。启动后点击中央按钮，计数从 0 变为 1。尚无产品业务功能。用户只需在最终验收时安装测试 APK。

## 云端构建

Linux 云机使用 JDK 21、Python 3、zip 和 Android 官方命令行工具。将命令行工具解压到 $HOME/android/cmdline-tools/latest，首次安装时阅读并接受适用的 SDK 许可。在仓库根目录运行以下命令。

```bash
export ANDROID_HOME="$HOME/android"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
sdkmanager 'platforms;android-35' 'build-tools;35.0.0' platform-tools
mkdir -p build
set -o pipefail
bash build.sh 2>&1 | tee build/build.log
```

脚本先执行 CounterTest，检查初始值及连续三次计数，再通过 javac、D8、AAPT2、zipalign 和 apksigner 生成并验签 build/demo.apk。仅使用本次成功构建的文件。最低支持 Android 8.0。

## GitHub Actions 与 UI 测试

为避免产生账单，默认跳过任务。管理员确认 Actions 计算及存储超额付费均已阻止后，在仓库 Settings → Secrets and variables → Actions → Variables 设置 ANDROID_FREE_CI 为 true。该变量只是开关，不能自行限制账单。随后推送、PR 或在默认分支合入工作流后手动 Run workflow 即可触发。Skipped 表示未执行。

工作流使用 KVM 启动 API 34 x86_64 模拟器。在仅连接一台已启动的测试模拟器的云机上，可用 python3 tests/ui.py 复测。脚本安装 APK、冷启动、读取 UI 层级、定位并点击按钮、断言文字变化。

在 Actions → Android → 对应运行 → Artifacts 下载 android- 开头的压缩包，保留 3 天。先查 sdk.log 和 build.log，再看 ui.log、logcat.log、before.png 和 after.png。失败时尽量保存 failure.png。模拟器未启动时查看 Actions 步骤日志。仅上传已生成的文件，测试失败时即使有 APK 也不能视为通过。日志可能包含设备信息，限仓库授权人员查阅。

## 发布

仅将同一提交通过全部测试的 APK 交付真机验收。允许测试设备从下载来源安装，检查启动、点击及重新启动后计数归零。每个全新运行器生成临时调试密钥，覆盖安装签名冲突时请使用独立测试设备，卸载会清除数据。

当前没有正式发布流程。正式发布前需确定生产包名和版本号，在受保护的发布环境配置持久签名密钥，按渠道生成签名 APK 或 AAB，复测升级和数据保留，完成真机验收并获得发布授权。禁止使用示例调试密钥发布或将密钥提交到仓库。
