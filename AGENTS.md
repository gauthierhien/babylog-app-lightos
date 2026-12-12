# Babylog for LightOS

This repo is a clone of [lightphone/light-sdk](https://github.com/lightphone/light-sdk) (remote `upstream`, SDK 0.4.4). Babylog lives only in `tool/` (`com.gauthierhien.babylog`); everything else is the SDK and stays untouched so `git pull upstream main` keeps working. Always pass `-R gauthierhien/babylog-app-lightos` to `gh` (plain `gh` resolves to upstream). Commits use code@hien.design (repo-local git config).

Spec: `spec.md` (French). Linear project: "Babylog App LightOS" (P-GAU-27), stories GAU-565 to GAU-576.

Conventions inherited from the Countdowns and Trails tools (`~/Projects/countdowns-app-lightos`, `~/Projects/trails-app-lightos`): command line only (no Android Studio), emulator AVD `LP3`, phone install with `tool/scripts/upload_tool.py` and the git-excluded `device/` keys, LightOS components first, bar labels in CAPS, no long-press, no animation, scroll wheel left to the system, plain JVM tests with `kotlin.test`. Never use the em-dash character.

The repo stays private until submission to tools.thelightphone.com; publishing steps need Gauthier's OK.
