# Black Shutters: privacy policy

Black Shutters controls roller shutters through a gateway that you run in your own home. The developer runs no
server and receives no data from the app.

## What the app stores, and where

- **On your phone:** your gateway's address, port, MQTT user name and password, the last open tab and the names
  of your relays. This stays on the phone. If you uninstall the app or clear its data, it is deleted.
- **On your gateway:** the app sends your commands, zones, timers and location (for sunrise and sunset) to the
  gateway on your local network. The gateway is your own device.
- **In your own Firebase project (optional):** if you set up remote control away from home, the app signs in to the
  Firebase project that **you** created, with the email and password you set up there. Commands and shutter states
  pass through that project. The project's settings come from your gateway. The developer has no access to your
  project. Google processes this data under the
  [Firebase privacy terms](https://firebase.google.com/support/privacy). The app keeps only Firebase's sign-in
  token on the phone, not your password.

## What the app does not do

- No analytics, advertising, crash reporting or tracking.
- No access to your contacts, location, camera, microphone or files. The location for sunrise and sunset is a
  number that you type in.
- Your data is not sold or shared with anyone.

## Deleting your data

Uninstall the app or clear its data to delete everything on the phone. To delete remote-control data, delete the
accounts or the whole project in your Firebase console.

## Contact

Questions: open an issue at https://github.com/Lukasz-Juranek/black-shutters/issues

Last updated: 10 December 2026
