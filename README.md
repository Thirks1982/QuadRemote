# Quad Remote v0.1.1

Android 8+ BLE MIDI controller for Neural DSP Quad Cortex. Requires Android MIDI support.

## Hardware test

1. Connect the M-VAVE adapter's MIDI output to the Quad Cortex MIDI IN. Power the adapter and select BLE MIDI mode.
2. Set the Quad Cortex MIDI input channel to 1 or OMNI. Enable Bluetooth on the phone. Android 8–11 may also need Location enabled for scanning.
3. Tap the Bluetooth icon, grant permissions and select the adapter. After a successful connection, disconnect and reopen the Bluetooth controls. The last adapter should appear first, even when offline.
4. In Settings, verify channel 1, send CC 43 value 0 for scene A and send a Program Change (0–127). Check the log and the hardware. The log shows the last 50 sends accepted by Android. It cannot confirm receipt.
5. Test tuner, tap tempo, scenes A–H and previous/next preset on Perform. Test Looper with a preset containing Looper X. Button highlights reflect local input only.

## Debug build

Use JDK 17, Android SDK 34 and Gradle 8.7. Run `gradle :app:assembleDebug`.
After a successful GitHub Actions **Debug APK** run, download **QuadRemote-v0.1.1-debug** under Artifacts and extract the APK.

Perform uses one A–H grid. It starts with direct scene selection without sending a mode change. Selecting Preset, Scene or Stomp sends CC 47 with value 0, 1 or 2 respectively. Preset and Stomp emulate physical switches, so the Quad Cortex mode order must match. The status bar shows the latest successful send on every tab.

## Rotation and layout checks

- Rotate both ways while connected. Verify the green Bluetooth icon, channel, tab, mode, bank, selections and log persist. Send another command without reconnecting.
- Check A–D above E–H on Perform and Presets, including the shortest landscape orientation with system navigation visible.
- Change scene and stomp colours independently in Settings. Restart and verify both preferences.
- Preset recall sends CC 0 and CC 32 (shown in the bank and setlist selectors) followed by the PC shown on the pad.
