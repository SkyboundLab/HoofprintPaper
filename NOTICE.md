# NOTICE

## Surveyor protocol implementation

HoofprintPaper includes a clean-room reimplementation of the [Surveyor](https://github.com/Sisby-folk/surveyor) landmark protocol (`folk.sisby.surveyor`) under `bridge/src/main/java/garden/hestia/hoofprintpaper/surveyor/`.

- **License:** [GNU LGPL v3.0 or later](https://www.gnu.org/licenses/lgpl-3.0.html)
- **Scope:** Landmark encoding, component types, packet framing, and packet classes.
- **Implementation notes:** Written in plain Java without Mojang code. Byte-level compatibility was verified against Surveyor's codecs, and golden captures in `bridge/src/test/resources/golden/` cover protocol interoperability. No behavioral changes were introduced beyond what the reimplementation required.

## Third-party projects

- **[Hoofprint](https://github.com/HestiMae/hoofprint)** by HestiMae — the client mod this bridge serves.
- **[Squaremap](https://github.com/jpenilla/squaremap)** by jpenilla — the web map targeted by the addon.
