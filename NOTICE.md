# LumaCue 0.2.0

Independent experiment. Nanlite, NANLINK, PavoTube, NEEWER and other product names belong to their respective owners. There is no affiliation or endorsement.

## Protocol attribution

The short, plain BLE UART frame layout and example frames used in the tests are based on [Nanlite RF and BLE protocol](https://gist.github.com/vmedea/434694c11092261fcac401b7a4b9a741) by Mara (vmedea), with corrections credited to Michal Hošna. Source license [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The four sample vectors were reformatted as Java test inputs. This implementation was written in Java for Android and adds a bounded stream decoder, serialization, validation and a host-timed fade. It does not include vendor app code, firmware, private keys or proprietary authentication routines.

The experimental legacy SNL commands were implemented independently in Java using the model list and wire behavior described by [NeewerLite-Python](https://github.com/taburineagle/NeewerLite-Python/blob/main/NeewerLite-Python.py) and the Bluetooth service descriptions in [NeewerLite](https://github.com/keefo/NeewerLite/blob/main/Docs/Codebase-Guide.md). Neither project is bundled.

## Build tooling

Gradle Wrapper files from Gradle v8.11.1 are distributed under the Apache License, Version 2.0. See gradle/Apache-2.0.txt and the original wrapper notices. The wrapper properties select the 8.11.1 distribution and include the published SHA-256. No Gradle code runs inside the app.
