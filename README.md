# K56 Diagnostics

[Guia em português](LEIA-ME.md) · Android 11+ · App version 1.0.1 · Portuguese UI

K56 Diagnostics records local performance samples while a game or emulator runs on Android. The initial target is the Kinhank K56. Hardware testing is pending.

## Record a session

Allow the floating indicator in Configurações. Shizuku is optional and grants powerful access. Enable it only after reviewing the code if you need foreground process or sensor measurements. Tap **Iniciar diagnóstico**, allow notifications and wait for the first sample. Open the game, then return and tap **Encerrar acompanhamento**. Skip the optional questionnaire with **Pular perguntas**. Look in Download/K56-Diagnostics or choose a destination manually.

The app has no internet permission. Reports can contain device details, app names and answers. Keep raw reports private. Share only reviewed, redacted summaries. Sensor availability varies by firmware. SurfaceFlinger timestamps cannot establish internal emulator FPS.

## Read a report offline

With Python 3.9+ in the project directory, replace the example package with the foreground app's exact package name.

```sh
python3 tools/resumo.py report.zip --app com.example.emulator
```

Omit --app for system metrics only. The JSON output includes sample count, observed span, minimum available system RAM, peak battery temperature and count of low-memory samples. The optional filter adds valid sample count, median and peak main-process PSS in MiB. Missing measurements appear as null. Each input member is limited to 64 MiB uncompressed.

## Build and test

Use Linux x86_64, Java 21 with keytool, Bash, curl, zip, unzip, OpenSSL and sha256sum. Review the Android SDK terms before downloading. From the project root run

```sh
bash prepare.sh
bash tests/test.sh
python3 -B -m unittest discover -s tests
bash build.sh
```

Preparation checks downloaded dependencies against toolchain.sha256. The APK is written to .build/K56-Diagnostics.apk. Keep the generated signing key and password private and backed up. A different key cannot update an existing installation. Export sessions before any installation changes.

## Contributing

Include device model, firmware, app version, sampling interval, access mode, steps and observed behavior. Use synthetic fixtures in tests. Never attach raw reports or signing files. For comparisons, repeat the same scene three times per build with identical settings, warm-up and charging state. Report missing samples and avoid inferring process memory savings from free system RAM.

## Licensing

Original code is available under the [MIT License](LICENSE). Maintained by Leonardo Neves Dutra ([@L30-n4rd0](https://github.com/L30-n4rd0)). Shizuku retains its own MIT notice in SHIZUKU-LICENSE. Android SDK and other build dependencies are downloaded separately.
