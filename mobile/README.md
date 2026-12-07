# Video Agent Mobile

The Android and iOS app is built with Expo and React Native and connects to the existing Spring Boot API.

## Run on a device or emulator

```bash
npm install
npm start
```

Install Expo Go on a physical device and scan the QR code, or press `a` / `i` in the Expo terminal to open an installed emulator. Type-check the app with `npm run typecheck`.

The default API address is `http://10.0.2.2:8080` on the Android emulator and `http://localhost:8080` on the iOS simulator. For a physical phone, open **Settings** in the app and enter the development computer's LAN address, such as `http://192.168.1.10:8080`. Keep the backend running, make sure the phone and computer share a network, and allow inbound connections to port 8080.

The app includes the dashboard, approval/rejection actions, workflow creation and lookup, agent status, and backend settings. Long script and video-prompt previews in lists are truncated at 900 characters; this does not impose an input limit on prompts.
