# Black Shutters

A minimal black Android app for Zigbee roller shutters. It talks to a small gateway at home
(an Orange Pi with a Zigbee dongle running Zigbee2MQTT) over MQTT on the local network.

- Opens on **Zones**, with **Open all / Stop / Close all** at the top and ▲ ■ ▼ for each zone
- **Shutters** tab: each shutter has ▲ ■ ▼ and a thin bar that shows how far open it is
- Every command shows a short message ("Closing zone Bedrooms"), so a tap is never silent
- Tap a shutter for a **position slider** and 0/25/50/75/100 % presets, plus setup: rename, reverse direction,
  calibration, zone membership and removal from the network
- **Zones** group shutters (Ground floor, Bedrooms, South side…) and move them together
- **Timers** open, close or set a position at a fixed time or at **sunrise / sunset** ± minutes, on chosen days,
  for all shutters, one zone or one shutter. Shows the next run, with **Run now** to test
- **Holiday mode** shifts every timer by a random amount (±20 min by default) so the house looks lived in.
  **Pause all timers** stops automatic moves
- **Add shutter** opens Zigbee pairing for 4 minutes with a countdown
- **Activity** lists the last actions, including ones made by timers or wall switches
- **Home-screen widget** with ▲ (open all) and ▼ (close all). It sends the command without opening the app
- Long-press the launcher icon for **Open all / Close all** shortcuts. They, and the widget, never open the app
- ⋮ → **Add widget to home screen** / **Add Open all / Close all icons** for launchers that hide app widgets (HyperOS)

Timers and zones live on the gateway, so they keep working while the phone is off. The app is connected only
while it's on screen.

Built with Kotlin and Jetpack Compose. It has its own tiny MQTT client, so it needs no libraries beyond AndroidX.
It needs Android 8.0 or newer.

## Gateway

The gateway side (Mosquitto, Zigbee2MQTT and `shutterd`, which runs the zones and timers) is installed by
`install.sh` from the `server` folder of the zigbee project. The app uses only these topics:

| Topic | Direction | Content |
|---|---|---|
| `shutters/state` | gateway → app, retained | bridge status, pairing state, every shutter's position |
| `shutters/config` | gateway → app, retained | zones, timers, location, holiday mode |
| `shutters/info` | gateway → app, retained | gateway clock, today's sunrise/sunset, next timer runs |
| `shutters/log` | gateway → app, retained | last actions |
| `shutters/cmd` | app → gateway | `{"action":"open","target":{"type":"zone","id":"…"}}` and friends |
| `shutters/config/set` | app → gateway | the whole config |

On first start the app opens Settings. Enter the gateway's address, port 1883, user `shutters` and the
password from `/etc/shutters.env` on the gateway. This is stored on the phone once and kept across updates
(it's lost only if the app is uninstalled or its data is cleared). The phone must be on the home Wi-Fi.

## Building

The Android SDK is not needed locally. Every push to `main` builds a signed APK on GitHub Actions and
publishes it on the **Releases** page. Open that page on your phone and install `BlackShutters.apk`
(allow "install unknown apps" for your browser).

The signing key is stored in the `KEYSTORE_B64` / `KEYSTORE_PASSWORD` repo secrets. Because of that,
new builds install as updates over old ones. Keep a backup of `keystore/release.p12`. It is gitignored.

Each build also makes `BlackShutters.aab`, the bundle that Google Play takes. It is signed with the same key,
which Play uses as the upload key. The privacy policy for the store listing is [PRIVACY.md](PRIVACY.md).

The app has no built-in home, Firebase project or location. Each user's gateway sends its own Firebase settings
(see `setup-firebase.sh` in the zigbee project), and the location for sunrise and sunset is set in Settings.

### Optional local build (Docker)

```sh
docker run --rm -v "$PWD":/project -w /project mingc/android-build-box gradle assembleDebug
```
