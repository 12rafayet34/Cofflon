# Cofflon Framework

[![Build](https://img.shields.io/badge/Build-GitHub%20Actions-blue?logo=github)](https://github.com/LyraVoid/Cofflon/actions/workflows/core.yml?query=event%3Apush+branch%3Amaster+is%3Acompleted) [![Channel](https://img.shields.io/badge/Follow-Telegram-blue.svg?logo=telegram)](https://t.me/Cofflon) [![Download](https://img.shields.io/badge/Download-GitHub%20Releases-orange?logo=github)](https://github.com/LyraVoid/Cofflon/releases)

## Introduction

A Zygisk module trying to provide an ART hooking framework which delivers consistent APIs with the OG Xposed, leveraging LSPlant hooking framework.

> Xposed is a framework for modules that can change the behavior of the system and apps without touching any APKs. That's great because it means that modules can work for different versions and even ROMs without any changes (as long as the original code was not changed too much). It's also easy to undo. As all changes are done in the memory, you just need to deactivate the module and reboot to get your original system back. There are many other advantages, but here is just one more: multiple modules can do changes to the same part of the system or app. With modified APKs, you have to choose one. No way to combine them, unless the author builds multiple APKs with different combinations.

## Supported Versions

Android 8.1 ~ 17

## Install

1. Install Magisk v24+ or a KernelSU build with Zygisk enabled
2. [Download](#download) and install Cofflon in your root manager
3. Reboot
4. Open Cofflon manager from notification
5. Have fun :)

## Download

- For stable releases, please go to [GitHub Releases page](https://github.com/LyraVoid/Cofflon/releases)
- For canary builds, please check [GitHub Actions](https://github.com/LyraVoid/Cofflon/actions/workflows/core.yml?query=branch%3Amaster)

Note: debug builds are only available in GitHub Actions.

## Get Help

**Only bug reports from THE LATEST DEBUG BUILD will be accepted.**

- GitHub issues: [Issues](https://github.com/LyraVoid/Cofflon/issues/)
- Troubleshooting: consult the [upstream guide](https://github.com/JingMatrix/Vector/issues/123) first
- (For Chinese speakers) 本项目只接受英语**标题**的issue。如果您不懂英语，请使用[翻译工具](https://www.deepl.com/zh/translator)

## For Developers

Developers are welcome to write Xposed modules with hooks based on Cofflon Framework. A module based on Cofflon framework is fully compatible with the original Xposed Framework, and vice versa, a Xposed Framework-based module will work well with Cofflon framework too.

- [Xposed Framework API](https://api.xposed.info/)
- [modern libxposed API](https://github.com/JingMatrix/libxposed-api)

Cofflon supports the `libxposed` API through the [module API](./xposed/) and the [service API](./services/) submodules. A successful build of [master](https://github.com/LyraVoid/Cofflon/tree/master) means those APIs are supported at those commits; developers are suggested to check out the same commits.

We use our own module repository. We welcome developers to submit modules to our repository, and then modules can be downloaded in Cofflon.

- [Xposed Module Repository](https://github.com/Xposed-Modules-Repo)

## Community Discussion

- Telegram: [@Cofflon](https://t.me/Cofflon)

Notice: This community channel doesn't accept any bug report, please use [Get Help](#get-help) to report.

## Credits

- [Magisk](https://github.com/topjohnwu/Magisk/): makes all these possible
- [XposedBridge](https://github.com/rovo89/XposedBridge): the OG Xposed framework APIs
- [Dobby](https://github.com/JingMatrix/Dobby): used for inline hooking
- [LSPlant](https://github.com/JingMatrix/LSPlant): the core ART hooking framework
- [LSPosed](https://github.com/LSPosed/LSPosed): upstream source
- [EdXposed](https://github.com/ElderDrivers/EdXposed): fork source
- [xz-embedded](https://github.com/tukaani-project/xz-embedded): decompression utilities
- ~[Riru](https://github.com/RikkaApps/Riru): provided a way to inject code into zygote process~
- ~[SandHook](https://github.com/ganyao114/SandHook/): ART hooking framework for SandHook variant~
- ~[YAHFA](https://github.com/rk700/YAHFA): previous ART hooking framework~
- ~[dexmaker](https://github.com/linkedin/dexmaker) and [dalvikdx](https://github.com/JakeWharton/dalvik-dx): to dynamically generate YAHFA hooker classes~
- ~[DexBuilder](https://github.com/LSPosed/DexBuilder): to dynamically generate YAHFA hooker classes~

## License

Cofflon is licensed under the **GNU General Public License v3 (GPL-3)** (http://www.gnu.org/copyleft/gpl.html).
