# Third-Party Notices

Blockerolli is licensed under the GNU General Public License v3.0 ([LICENSE](LICENSE)). The following third-party open-source components and data sources are used or bundled under GPL-3.0-compatible permissive licenses:

## StevenBlack/hosts (`alternates/porn-only/hosts`)

- **Bundled asset**: `app/src/main/assets/adult_hosts.txt.gz` (76,838 unique adult domain entries, normalized and gzip-compressed for fast O(labels) on-device lookup)
- **Source**: <https://github.com/StevenBlack/hosts> (`alternates/porn-only/hosts`)
- **License**: MIT License
- **Copyright**: Copyright © 2026 Steven Black

```
The MIT License (MIT)

Copyright © 2026 Steven Black

Permission is hereby granted, free of charge, to any person obtaining a copy of
this software and associated documentation files (the “Software”), to deal in
the Software without restriction, including without limitation the rights to
use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies
of the Software, and to permit persons to whom the Software is furnished to do
so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED “AS IS”, WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS
FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR
COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER
IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN
CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
```

## Yahoo OpenNSFW & `devzwy/open_nsfw_android` (`nsfw2.tflite`)

- **Build-fetched asset**: `app/src/main/assets/nsfw_open.tflite` (downloaded and SHA-256 verified at build time; quantized 5.95 MB ResNet-50 on-device NSFW image classifier)
- **Original model**: Yahoo OpenNSFW (<https://github.com/yahoo/open_nsfw>) — BSD 2-Clause License, Copyright © 2016 Yahoo Inc.
- **TFLite conversion**: `devzwy/open_nsfw_android` (<https://github.com/devzwy/open_nsfw_android>) — Apache License 2.0

```
BSD 2-Clause License (Yahoo OpenNSFW)

Copyright (c) 2016, Yahoo Inc.
All rights reserved.

Redistribution and use in source and binary forms, with or without
modification, are permitted provided that the following conditions are met:

1. Redistributions of source code must retain the above copyright notice, this
   list of conditions and the following disclaimer.
2. Redistributions in binary form must reproduce the above copyright notice,
   this list of conditions and the following disclaimer in the documentation
   and/or other materials provided with the distribution.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
DISCLAIMED.
```

## Google AI Edge LiteRT (`com.google.ai.edge.litert:litert`)

- **Dependency**: `com.google.ai.edge.litert:litert:1.4.2` (on-device neural network runtime used strictly offline in RAM)
- **Source**: <https://github.com/google-ai-edge/LiteRT>
- **License**: Apache License 2.0
- **Copyright**: Copyright © The LiteRT Authors

