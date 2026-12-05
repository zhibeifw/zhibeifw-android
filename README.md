# 智悲佛网 Android 版

支持 Android 10 及以上的手机、平板和 Android TV。下载版在应用内检查更新，Google Play 版通过商店更新。

## 本地构建

在 Android Studio 中打开 `android/`，选择 `siteDebug` 或 `playDebug`。也可以在配置好 Android SDK 和 JDK 的环境里运行：

```sh
cd android
./gradlew :app:assembleSiteDebug :app:assemblePlayDebug
./gradlew :app:testSiteDebugUnitTest :app:testPlayDebugUnitTest
```

这两个调试构建使用开发机的调试签名。根目录的 `Version.xcconfig` 提供版本信息，`doc/test-vectors/` 包含共用行为用例。
