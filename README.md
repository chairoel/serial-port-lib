# serial-port-lib

[![CI](https://github.com/chairoel/serial-port-lib/actions/workflows/ci.yml/badge.svg)](https://github.com/chairoel/serial-port-lib/actions/workflows/ci.yml)
[![Release](https://github.com/chairoel/serial-port-lib/actions/workflows/release-please.yml/badge.svg)](https://github.com/chairoel/serial-port-lib/actions/workflows/release-please.yml)
[![JitPack](https://jitpack.io/v/chairoel/serial-port-lib.svg)](https://jitpack.io/#chairoel/serial-port-lib)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

**Android Serial Port Library** with native JNI integration, Kotlin-first API, and support for accessing serial devices via `/dev/tty*` nodes.  
Includes a [sample-app](./sample-app) to demonstrate usage.

## <br>

## 📑 Table of Contents

- [✨ Features](#-features)
- [📦 Installation](#-installation)
- [🚀 Usage Example](#-usage-example)
- [🔁 Request and reply](#-request-and-reply)
- [🔎 Device serial number](#-device-serial-number)
- [📂 Sample App](#-sample-app)
- [🖥️ Example Output](#️-example-output)
- [⚠️ Troubleshooting](#️-troubleshooting)
- [🤝 Contributing](#-contributing)
- [📄 License](#-license)

## <br>

## ✨ Features

- Public API limited to serial communication and device identity
- `suspend` connect/send and `Flow` for incoming bytes
- `BaudRate` and `Parity` enums
- Request-reply helper with timeout
- Device hardware serial through `DeviceInfo`
- Native JNI integration using CMake
- Distributed via **JitPack**

## <br>

## 📦 Installation

Add **JitPack** repository in your root `settings.gradle(.kts)`:

```gradle
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

Then add the dependency in your module (e.g., `app/build.gradle(.kts)`):

```gradle
dependencies {
    implementation("com.github.chairoel:serial-port-lib:LATEST_VERSION")
}
```

👉 Check the [JitPack badge](https://jitpack.io/#chairoel/serial-port-lib) for the latest version.

## <br>

## 🚀 Usage Example

Access the serial port through `SerialModuleAccess`:

```kotlin
import com.mascill.serialport.BaudRate
import com.mascill.serialport.SerialModuleAccess
import kotlinx.coroutines.launch

val serial = SerialModuleAccess()

launch {
    serial.incoming.collect { bytes ->
        // RX payload, not on the main thread unless you switch
    }
}

serial.connect("ttyS1", BaudRate.B57600)
    .onSuccess {
        serial.sendDataBytes(byteArrayOf(0x01, 0x02))
        serial.sendDataText("Hello")
    }

serial.disconnect()
```

### Typical flow:

1. Create one `SerialModuleAccess` per serial port.
2. Collect `incoming` from one coroutine.
3. Call `connect()` with the port name (without `/dev/`) and a `BaudRate`. Default parity is `Parity.NONE`.
4. Use `sendDataBytes()` or `sendDataText()` and check the `Result`.
5. Call `disconnect()` when done. It is safe to call more than once.

`portName` is written without `/dev/`. Frames are 8 data bits and 1 stop bit.

> **Note:** The library communicates directly with Linux device nodes (`/dev/tty*`). Ensure your Android device or board exposes the serial port you want to use.

Cancelling a coroutine does not abort a native open or write that is already running. `disconnect()` returns without blocking, ends a waiting `sendAndReceive()`, and makes an in-flight `connect()` fail. A write that is already running is not aborted and may still succeed. The port is closed in the background, and the next `connect()` on the same instance waits until that is done.

### Share one instance per port

`SerialModuleAccess()` is not a singleton. Every call returns a new, independent instance.

An instance only knows about the port that it opened itself, and the library does not lock the device node. Two instances can therefore open the same port. Each received byte is read only once, so the data is split between them and neither one gets the complete message.

```kotlin
// Wrong: two instances reading the same port
val a = SerialModuleAccess()
val b = SerialModuleAccess()

a.connect("ttyS1", BaudRate.B9600) // succeeds
b.connect("ttyS1", BaudRate.B9600) // can also succeed
```

Create the instance once and share it. Use your dependency injection framework as a singleton, or a plain Kotlin `object`:

```kotlin
object SerialProvider {
    val serial = SerialModuleAccess()
}
```

Use separate instances only for different ports.

`DeviceInfo()` holds no port and no `Context`, so creating it more than once is safe.

## <br>

## 🔁 Request and reply

```kotlin
serial.sendAndReceive(
    data = command,
    isComplete = { bytes -> isFullFrame(bytes) },
).onSuccess { reply ->
    // parse reply
}.onFailure {
    // no reply, or the write failed
}
```

Reply bytes from `sendAndReceive()` are not emitted on `incoming`. Use `clearIncoming()` only for listen-only flows.

## <br>

## 🔎 Device serial number

`DeviceInfo` reads the **Android device** serial, not a port name and not a device on the serial cable.

```kotlin
import com.mascill.serialport.DeviceInfo

val info = DeviceInfo().getHardwareSerialNumber(applicationContext)
if (info != null) {
    // info.value, info.source
}
```

`null` means no hardware source succeeded. The library does not return `ANDROID_ID`.

`Build.getSerial()` may need `READ_PHONE_STATE` in the consuming app. The library does not declare that permission. Shell sources such as `getprop ro.serialno` are tried first and do not need root.

## <br>

## 📂 Sample App

Check the [sample-app](./sample-app) for a full working Android project.  
It demonstrates how to:

- Show, copy, and refresh the device hardware serial
- List `/dev/tty*` ports
- Open a serial port, send text, and display incoming bytes

## <br>

## 🖥️ Example Output

Running the [sample-app](./sample-app), you might see log output similar to:

```
I/SerialPort: Opened port /dev/ttyS1 at 9600 baud
I/SerialPort: >>> Sending: Hello Serial!
I/SerialPort: <<< Received: Hello Serial!
```

Or if you connect to an external device:

```
I/SerialPort: <<< Received: Temperature=27.3°C
I/SerialPort: <<< Received: Humidity=62%
```

> The actual output depends on your connected device and baud rate settings.

## <br>

## ⚠️ Troubleshooting

- **Permission denied when opening `/dev/tty*`**  
  On stock Android devices, access to `/dev/tty*` may be restricted by SELinux.  
  👉 Solution: use a rooted device or a custom Android build that exposes the serial port.

- **No such file or directory**  
  The specified port (e.g., `/dev/ttyS1`) does not exist.  
  👉 Run `adb shell ls /dev/tty*` to check available ports on your device.

- **Received garbled/incorrect data**  
  Make sure the baud rate and other parameters match the connected device (e.g., 9600, 115200).

- **App crash on unsupported hardware**  
  If the target Android device has no exposed serial node, the library cannot open the port.  
  👉 Verify hardware support first.

## <br>

## 🤝 Contributing

Contributions are welcome!  
For major changes, please open an issue first to discuss your ideas.

The official contribution, pull request, and versioning rules are in [docs/CONTRIBUTING.md](docs/CONTRIBUTING.md).

Short version:

- Open a pull request to `master` with conventional commits.
- The library version changes only when the Release PR is merged.
- Only changes that affect the `serial-port` library bump the version and appear in the changelog.

## <br>

## 📄 License

This project is licensed under the [MIT License](LICENSE).
