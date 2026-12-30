# Changelog

## [0.4.0](https://github.com/chairoel/serial-port-lib/compare/v0.3.0...v0.4.0) (2026-12-30)


### ⚠ BREAKING CHANGES

* **serial-port:** SerialModuleAccess is now a suspend and Flow API in com.mascill.serialport. SerialHelper, SerialControl, BaudRates, ParityOptions, and the old callback connect methods are no longer public.

### Features

* **sample-app:** replace the launcher with a Compose screen ([cd6831c](https://github.com/chairoel/serial-port-lib/commit/cd6831cdbaf936a6f1499b0d07e0ffb126718ec7))
* **serial-port:** add DeviceInfo for the device hardware serial ([fae9b94](https://github.com/chairoel/serial-port-lib/commit/fae9b9418e84c89a3ad95cbfa676a3f9b1491653))
* **serial-port:** expose only the suspend serial session API ([3ff480c](https://github.com/chairoel/serial-port-lib/commit/3ff480c99702e2a508cc87b9c9de5827693bab86))


### Bug Fixes

* **serial-port:** close the port off the caller thread on disconnect ([df1b1ea](https://github.com/chairoel/serial-port-lib/commit/df1b1ea9161ae4d43a2dfe58db362f8f33d31079))
* **serial-port:** keep SerialPort and mFd in consumer rules ([70818df](https://github.com/chairoel/serial-port-lib/commit/70818dfebff448adec20bffe68f9619cefd5e9a1))
* **serial-port:** stop pending work when disconnect is called ([e409e87](https://github.com/chairoel/serial-port-lib/commit/e409e870b611ae7c95716f78fc1ce0d663a032a2))
* **serial-port:** stop the read thread before closing the port ([42d4f58](https://github.com/chairoel/serial-port-lib/commit/42d4f588f3fe38f9e749ec41188c75c9da4db110))


### Refactors

* **serial-port:** drop redundant public modifier from DeviceInfo ([91402f0](https://github.com/chairoel/serial-port-lib/commit/91402f014e0058a919b5fec834fd993d79c2a9a2))

## [0.3.0](https://github.com/chairoel/serial-port-lib/compare/v0.2.17...v0.3.0) (2026-12-23)


### Features

* **serial-port:** add byte-level session API to SerialModuleAccess ([927621e](https://github.com/chairoel/serial-port-lib/commit/927621e3b849539e11ab61010cad1f533890412a))
* **serial-port:** add byte-level session API to SerialModuleAccess ([e35e67c](https://github.com/chairoel/serial-port-lib/commit/e35e67c5c53779fa2104b7ce742ed8f99547c628))


### Bug Fixes

* **serial-port:** report write failures from sendDataSerial ([cb5f4a2](https://github.com/chairoel/serial-port-lib/commit/cb5f4a236fa47f8ddbd2dc9fda9b6145712e10eb))

## [0.2.17](https://github.com/chairoel/serial-port-lib/compare/v0.2.16...v0.2.17) (2026-12-21)


### Bug Fixes

* add _isOpen guard in SerialHelper.open() to prevent double-open ([cc8c975](https://github.com/chairoel/serial-port-lib/commit/cc8c97570723c6be2f72d0ef2350820cb892c759))
* add flush() and exception logging in SerialHelper.send() ([9143291](https://github.com/chairoel/serial-port-lib/commit/9143291b2a3f50b040ad5ae941d115364b60297c))
* add interrupt() in ReadThread.stopReading() to unblock thread ([bbce65f](https://github.com/chairoel/serial-port-lib/commit/bbce65f6630468352b4ba8b7c0268fcd959aa874))
* add isOpen guard in SerialModuleAccess.connect() ([9cd2fee](https://github.com/chairoel/serial-port-lib/commit/9cd2fee1920c6b22cd5a3bdc2c566bf1fa5dfab5))
* close fd on invalid baudrate to prevent resource leak ([8a4a07a](https://github.com/chairoel/serial-port-lib/commit/8a4a07a4e572bbfe75b34e99353ca7f1349cd82b))
* destroy SendThread and clean streams in SerialHelper.close() ([13723e8](https://github.com/chairoel/serial-port-lib/commit/13723e87d0bca596da714c9a0a7e06260fb62645))
* **serial-port:** implement native setParity() and apply it when port is open ([062b6d4](https://github.com/chairoel/serial-port-lib/commit/062b6d4f85378f65153b596dc593cd5bc0286976))
* **serial-port:** init ctrlbits and check ioctl TIOCMGET result ([127e000](https://github.com/chairoel/serial-port-lib/commit/127e00086266a53d39bf68c111b084399f48cb7c))
* **serial-port:** replace global fd with local fd and pass to set_serial_port() ([11bd517](https://github.com/chairoel/serial-port-lib/commit/11bd517d91643b10bb931bd3c6f24b1cb3037e7e))
* **serial-port:** resolve 12 bugs found in serial-port library review ([4ef4de6](https://github.com/chairoel/serial-port-lib/commit/4ef4de6d3366c94bececcb4bfbacc465f6f69004))
* **serial-port:** use TAG constant and print real fields in getListPort() log ([98d10fb](https://github.com/chairoel/serial-port-lib/commit/98d10fb614acbdc6ed776b0a533ea4482041c560))
* use c_iflag instead of c_cflag for XON/XOFF flags ([d3a9b3b](https://github.com/chairoel/serial-port-lib/commit/d3a9b3b45d579b6c55d612ffbf573bb4e6b6c404))
* use CS6 instead of CS5 for 6-bit data width ([9dab17e](https://github.com/chairoel/serial-port-lib/commit/9dab17eb438c460c6d509497d80ff0b05ffc734f))

## [0.2.16](https://github.com/chairoel/serial-port-lib/compare/v0.2.15...v0.2.16) (2025-09-09)


### Bug Fixes

* **serial-port:** move DispatchQueueThread to module, update SerialControl, and integrate in sample MainActivity ([6d0fbdc](https://github.com/chairoel/serial-port-lib/commit/6d0fbdcc9c0fd23038ec9c273f4e232dec1484d8))
* **serial-port:** move DispatchQueueThread to module, update SerialControl, and integrate in sample MainActivity ([91c83cf](https://github.com/chairoel/serial-port-lib/commit/91c83cf841805dc0784ccc80f5b66e8cbf4fbba7))

## [0.2.15](https://github.com/chairoel/serial-port-lib/compare/v0.2.14...v0.2.15) (2025-09-09)


### Bug Fixes

* **jitpact:** update jitpack config ([f8e38f6](https://github.com/chairoel/serial-port-lib/commit/f8e38f6b30a6a65ae216138737982d6939513ccc))
* **jitpact:** update jitpack config ([42ab579](https://github.com/chairoel/serial-port-lib/commit/42ab5794d09077f3f2cb5f47a9098453e7997351))

## [0.2.14](https://github.com/chairoel/serial-port-lib/compare/v0.2.13...v0.2.14) (2025-09-09)


### Bug Fixes

* **jitpact:** update jitpack config ([657d890](https://github.com/chairoel/serial-port-lib/commit/657d890cb2be0dc29f183df6119f3d6c2f4bbe2f))
* **jitpact:** update jitpack config ([da127e0](https://github.com/chairoel/serial-port-lib/commit/da127e0beb885551dfcaadf8708724270a68135e))

## [0.2.13](https://github.com/chairoel/serial-port-lib/compare/v0.2.12...v0.2.13) (2025-09-09)


### Bug Fixes

* **config:** remove ndk 28 from build gradle and update jitpack config ([683a265](https://github.com/chairoel/serial-port-lib/commit/683a265af7368c968971a251f0a4a72a8a41c3ee))
* **config:** remove ndk 28 from build gradle and update jitpack config ([f2b5052](https://github.com/chairoel/serial-port-lib/commit/f2b50525a1df867460a528ecc070a8a2bb5f305e))

## [0.2.12](https://github.com/chairoel/serial-port-lib/compare/v0.2.11...v0.2.12) (2025-09-09)


### Bug Fixes

* **jitpack:** accept Android/NDK licenses & use cmdline-tools sdkmanager ([26079d2](https://github.com/chairoel/serial-port-lib/commit/26079d21dd69336a8f2c69d625da75da0db6c85a))
* **jitpack:** accept Android/NDK licenses & use cmdline-tools sdkmanager ([ef5a367](https://github.com/chairoel/serial-port-lib/commit/ef5a367d45a99b2ce8a36eb259751b35b6a8c238))

## [0.2.11](https://github.com/chairoel/serial-port-lib/compare/v0.2.10...v0.2.11) (2025-09-09)


### Bug Fixes

* **jitpack:** accept NDK licenses via cmdline-tools and simplify Gradle command ([98a56b1](https://github.com/chairoel/serial-port-lib/commit/98a56b1e81f5c38229527ed77227e5f92e6c09cd))
* **jitpack:** accept NDK licenses via cmdline-tools and simplify Gradle command ([c07fa8f](https://github.com/chairoel/serial-port-lib/commit/c07fa8f4a1ec0b8e3335c9f0ed3bfbdf949dfe28))

## [0.2.10](https://github.com/chairoel/serial-port-lib/compare/v0.2.9...v0.2.10) (2025-09-09)


### Bug Fixes

* **jitpack:** update to allow Gradle to install NDK/CMake ([4572b8d](https://github.com/chairoel/serial-port-lib/commit/4572b8dcca61de22aa1cc5726a85d5d74f28138e))
* **jitpack:** update to allow Gradle to install NDK/CMake ([317a871](https://github.com/chairoel/serial-port-lib/commit/317a871fa2203e5a796492b00ced5b7878492c79))

## [0.2.9](https://github.com/chairoel/serial-port-lib/compare/v0.2.8...v0.2.9) (2025-09-09)


### Bug Fixes

* **jitpack:** stable Android build with NDK r28 ([034ba33](https://github.com/chairoel/serial-port-lib/commit/034ba339085c01e189341ccc540d58cfc8323e62))
* **jitpack:** stable Android build with NDK r28 ([7f435f1](https://github.com/chairoel/serial-port-lib/commit/7f435f18bc4124caf1d0c41eb318cc163737c579))

## [0.2.8](https://github.com/chairoel/serial-port-lib/compare/v0.2.7...v0.2.8) (2025-09-08)


### Bug Fixes

* **jitpack:** force sdk.dir to JitPack SDK & ensure cmdline-tools sdk manager flow ([7afa472](https://github.com/chairoel/serial-port-lib/commit/7afa4726ce6a2671b3cce14d9efc64d1283b5718))
* **jitpack:** force sdk.dir to JitPack SDK & ensure cmdline-tools sdkmanager flow ([58a5000](https://github.com/chairoel/serial-port-lib/commit/58a50001b7012918ed73542b1f503b6cad480601))

## [0.2.7](https://github.com/chairoel/serial-port-lib/compare/v0.2.6...v0.2.7) (2025-09-08)


### Bug Fixes

* **jitpack:** stop tracking local.properties and enforce repo-wide ignore ([a65f1ff](https://github.com/chairoel/serial-port-lib/commit/a65f1ffbc34f3a278cdc88650a8837f87e3e775a))
* **jitpack:** stop tracking local.properties and enforce repo-wide ignore ([7157f06](https://github.com/chairoel/serial-port-lib/commit/7157f0663acb0b327849e775021df6b12de41dba))

## [0.2.6](https://github.com/chairoel/serial-port-lib/compare/v0.2.5...v0.2.6) (2025-09-08)


### Bug Fixes

* **jitpack:** update readme for trigger jitpack ([3f469f3](https://github.com/chairoel/serial-port-lib/commit/3f469f35524c6cda547216016bf95cfe7f8608a9))

## [0.2.5](https://github.com/chairoel/serial-port-lib/compare/v0.2.4...v0.2.5) (2025-09-08)


### Bug Fixes

* **jitpack:** use cmdline-tools sdkmanager & fix Gradle task paths ([33ba1e6](https://github.com/chairoel/serial-port-lib/commit/33ba1e60a845f3ae108b22d6da01870ef3b021cf))
* **jitpack:** use cmdline-tools sdkmanager & fix Gradle task paths ([2236a97](https://github.com/chairoel/serial-port-lib/commit/2236a976609003e5eb9ee4150f01e98079fa74fd))

## [0.2.4](https://github.com/chairoel/serial-port-lib/compare/v0.2.3...v0.2.4) (2025-09-08)


### Bug Fixes

* **ci/jitpack:** accept SDK/NDK licenses to fix JitPack build ([758e0d1](https://github.com/chairoel/serial-port-lib/commit/758e0d1987deeaf397af12d03f19450d0466b91a))
* **ci/jitpack:** accept SDK/NDK licenses to fix JitPack build ([d84b24e](https://github.com/chairoel/serial-port-lib/commit/d84b24e4458ddae5207a412dbb32f2a026c5eafb))

## [0.2.3](https://github.com/chairoel/serial-port-lib/compare/v0.2.2...v0.2.3) (2025-09-08)


### Bug Fixes

* **build:** move native compile flags to CMake and remove empty cppFlags ([1234cea](https://github.com/chairoel/serial-port-lib/commit/1234cea01b3c966d7ff754efa0af6ef820e3bd94))
* **build:** move native compile flags to CMake and remove empty cppFlags ([7b8197f](https://github.com/chairoel/serial-port-lib/commit/7b8197f98ea94cb18a906b4551dc9fcf0a7e5372))

## [0.2.2](https://github.com/chairoel/serial-port-lib/compare/v0.2.1...v0.2.2) (2025-09-04)


### Bug Fixes

* **docs:** correct link in README ([0bfe650](https://github.com/chairoel/serial-port-lib/commit/0bfe6503466d6e62ce44f097051f680c57f5a8d0))
* **docs:** correct link in README ([bb46f98](https://github.com/chairoel/serial-port-lib/commit/bb46f9892b4533e9714de115583adb0e240689e2))
* **docs:** update README and configure release-please ([f1e11f0](https://github.com/chairoel/serial-port-lib/commit/f1e11f04e54348d9983bdd5a20d053a84b2b978e))
* **docs:** update README and configure release-please ([a76f70c](https://github.com/chairoel/serial-port-lib/commit/a76f70c0e681ce8ad6f9cdc9d1f3fcfa1f0c5f5c))
