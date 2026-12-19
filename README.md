# Quad Remote

Android remote for the Neural DSP Quad Cortex over MIDI (BLE MIDI or USB).

Open this folder in Android Studio (Ladybug or newer), let Gradle sync, run on a phone (Android 8+).

## Hardware note
The Quad Cortex only has USB-B and 5-pin DIN MIDI — no built-in Bluetooth.
- Bluetooth: use a BLE-MIDI to 5-pin DIN adapter (e.g. WIDI Master / Bud Pro, M-Vave Chocolate...) into the QC's MIDI IN.
- USB: phone USB-C -> QC USB-B (OTG). Shows up as "USB" in the Connect list.

## QC setup
Settings > Device > MIDI: set MIDI Input Channel to OMNI (or match the app's channel, default 1).
Stomp buttons press the QC footswitches, so they act on stomps only when the QC is in Stomp mode.
