# Baby Log

A quiet log of your baby's naps, nights, feeds and diapers, with a timeline of the day and trends over a week or a month.

<p align="center">
  <img src="screenshots/1-timeline.png" width="32%" alt="The timeline of the day, with a nap in progress">
  <img src="screenshots/4-trends-sleep.png" width="32%" alt="Sleep over the last 7 days">
  <img src="screenshots/5-growth.png" width="32%" alt="Weigh-ins on the WHO growth curves">
</p>

**[Get Baby Log on the Light Tool Library](https://tools.thelightphone.com/tools/gauthierhien-baby-log)**

## What it does

- **A timeline of the day.** Every entry in order, with awake times between sleeps, and what is in progress (a nap, a feed) at the top with a STOP button.
- **13 kinds of entries.** Nap, bottle, breastfeeding (left and right, with a switch), diaper, woke up, bedtime, night waking, pumping, solids, temperature, medication, weigh-in and a free-text note. One tap logs most of them.
- **Edit anything after the fact.** Started a nap late? Change its start time, its day, its details, or delete it.
- **Trends.** Sleep, feeding, diapers and health over the last 7 or 30 days, with the key figures first and bars by day.
- **Growth curve.** Weigh-ins on the WHO weight-for-age curves, with the baby's percentile.
- **Your units.** ml or oz, °C or °F, kg or lb.
- **Nothing more.** No nap predictions, no reminders, no account.

## Privacy

Everything you log stays on your phone, in the tool's folder (visible in the Light Tool Manager, and included in your LightOS backups). There is no account, no analytics and no tracking, and the tool makes no network request at all.

`tool/lighttool.toml` declares no permission and the tool's code has no network access. (The final APK still lists Android's `INTERNET` permission because libraries of the Light SDK itself declare it; Baby Log never uses it.)

## Growth data

The growth curve uses the WHO Child Growth Standards (2006), weight-for-age, birth to 24 months, bundled with the tool. It is a reference for parents, not medical advice: ask your pediatrician about your baby's growth.

## Build from source

You need JDK 17 and the Android SDK, with `JAVA_HOME` and `ANDROID_HOME` set.

```bash
./gradlew :tool:testDebugUnitTest :tool:assembleDebug
```

The APK is written to `tool/build/outputs/apk/debug/`. To put it on a Light Phone III, see [sideloading](docs/sideloading).

## Built with the Light SDK

Baby Log is a community tool for LightOS, not made by Light. Its code is in [`tool/`](tool). The rest of this repository is the [Light SDK](https://github.com/lightphone/light-sdk) it is built against; to make your own tool, start there.

## License

MIT, see [LICENSE](LICENSE).
