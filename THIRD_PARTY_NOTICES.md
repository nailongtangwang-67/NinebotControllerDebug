# Third-party notices

This repository is an independent Android BLE controller debugger. It is not
affiliated with or endorsed by Ninebot/Segway.

## RideCurrent

- Source: https://github.com/KanameRana0222/RideCurrent
- License: Apache License 2.0 (see `LICENSE-RideCurrent-Apache-2.0.txt`)
- Used for: Ninebot Encryption2 packet codec design reference, GATT UART UUIDs,
  telemetry field structure and the request/response session pattern.

## NinebotDebug

- Source: https://github.com/EVWD1337/NinebotDebug (v2.9.2 snapshot)
- Copyright: (c) 2026 ReaWork
- License: MIT (see `LICENSE-NinebotDebug-MIT.txt`)
- Used for: DIS/TFT/MCU IAP protocol details, the Ninebot TEA container and
  the MZ3 30 lighting firmware builder sources (`src/com/reawork/tftpatcher/`),
  plus firmware assets under `assets/` and the generated firmware under `firmware/`.

## Firmware images

The stock/base firmware images in `assets/dis/` originate from NinebotDebug.
The nitrogen lighting firmware under `firmware/` is generated from the base
image by the builder in this repository. Firmware is not authored by this
project and is not covered by the MIT license of the source. See
`FIRMWARE_ASSETS_NOTICE.md`.

## Trademarks

Ninebot, Segway and related marks belong to their respective owners.