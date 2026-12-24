# README research

24 December 2026. **35 README files** downloaded from GitHub and compared. 18 are Android projects or libraries, like ours. Structure was measured by a small
script. The notes come from the headings and the matching passages, not from reading every file to the end. Star counts and downloads were not collected.

## What we found

| Pattern | Projects |
|---|---|
| Pictures | 31 of 35 |
| Tells how to contribute | 30 |
| Mentions the license | 28 |
| Mentions security | 15 |
| Tables | 6 |
| Diagram written in Mermaid | 1 |

## What it changed in our README

| Finding | Our decision |
|---|---|
| Strong openings say what the thing is in one sentence | Banner, one sentence, then the test-version warning |
| AntennaPod, Aegis and StreetComplete show real screenshots early | Six real screens directly after the overview |
| Aegis publishes checksums; Termux warns about signatures | Both are on our release page |
| Organic Maps lists what it leaves out; none of the safety apps lists its limits | "Limits" is its own section: for a safety app it matters more than features |
| Now in Android goes features, screenshots, architecture, tests | Same order |
| Appwrite puts the architecture into Mermaid | One diagram, with the real class names |
| Signal and Bitwarden give exact setup and reporting steps | Tested commands, and [SECURITY.md](../../SECURITY.md) for private reports |
| Many badges are noise | Four badges with fixed facts, none with live numbers |
| Long lists of contributors, sponsors and social buttons | Left out; one short contact section |

## The 35 projects

| # | Project | Lines | Pictures | What we took from it |
|---|---|---|---|---|
| 1 | [facebook/react](https://github.com/facebook/react) | 79 | 5 | Three short reasons, then documentation |
| 2 | [vercel/next.js](https://github.com/vercel/next.js) | 51 | 5 | Centered logo and title, then very little text |
| 3 | [flutter/flutter](https://github.com/flutter/flutter) | 129 | 11 | Logo for light and dark, three clear benefits |
| 4 | [supabase/supabase](https://github.com/supabase/supabase) | 289 | 11 | Feature checklist, then "How it works" with a diagram |
| 5 | [firebase/firebase-android-sdk](https://github.com/firebase/firebase-android-sdk) | 231 | 0 | Table of contents, test commands with setup |
| 6 | [appwrite/appwrite](https://github.com/appwrite/appwrite) | 307 | 8 | Architecture as a diagram in the README |
| 7 | [tailwindlabs/tailwindcss](https://github.com/tailwindlabs/tailwindcss) | 37 | 5 | Minimal: logo, badges, links |
| 8 | [shadcn-ui/ui](https://github.com/shadcn-ui/ui) | 18 | 1 | Under 20 lines, one picture |
| 9 | [fastapi/fastapi](https://github.com/fastapi/fastapi) | 534 | 27 | Key features with facts behind them |
| 10 | [spring-projects/spring-boot](https://github.com/spring-projects/spring-boot) | 120 | 0 | Says exactly where to get help |
| 11 | [tensorflow/tensorflow](https://github.com/tensorflow/tensorflow) | 169 | 11 | Points to security updates next to installation |
| 12 | [langchain-ai/langchain](https://github.com/langchain-ai/langchain) | 81 | 5 | Quick start directly after the introduction |
| 13 | [excalidraw/excalidraw](https://github.com/excalidraw/excalidraw) | 166 | 22 | Large product picture before any text |
| 14 | [appsmithorg/appsmith](https://github.com/appsmithorg/appsmith) | 387 | 317 | Installation choices as a table |
| 15 | [calcom/cal.com](https://github.com/calcom/cal.com) | 838 | 16 | "Built with" list and step-by-step setup |
| 16 | [RocketChat/Rocket.Chat](https://github.com/RocketChat/Rocket.Chat) | 120 | 9 | Sections for different readers |
| 17 | [signalapp/Signal-Android](https://github.com/signalapp/Signal-Android) | 71 | 1 | Separate paths for bugs, ideas, code and support |
| 18 | [bitwarden/android](https://github.com/bitwarden/android) | 280 | 0 | Exact setup steps and a list of every library with its purpose |
| 19 | [android/nowinandroid](https://github.com/android/nowinandroid) | 208 | 5 | Features, screenshots, architecture, tests in this order |
| 20 | [android/architecture-samples](https://github.com/android/architecture-samples) | 66 | 1 | "Who is it for?" and "What is it not?" |
| 21 | [material-components/material-components-android](https://github.com/material-components/material-components-android) | 68 | 1 | Shows the maintenance state at the top |
| 22 | [robolectric/robolectric](https://github.com/robolectric/robolectric) | 133 | 4 | Smallest working example first |
| 23 | [square/okhttp](https://github.com/square/okhttp) | 282 | 0 | Explains behavior in bad networks |
| 24 | [thunderbird/thunderbird-android](https://github.com/thunderbird/thunderbird-android) | 101 | 5 | Download, help, then contributing |
| 25 | [tuskyapp/Tusky](https://github.com/tuskyapp/Tusky) | 9 | 3 | Icon and download links only |
| 26 | [AntennaPod/AntennaPod](https://github.com/AntennaPod/AntennaPod) | 45 | 14 | Row of real screenshots |
| 27 | [organicmaps/organicmaps](https://github.com/organicmaps/organicmaps) | 215 | 20 | Says plainly what it leaves out: no ads, no tracking |
| 28 | [streetcomplete/StreetComplete](https://github.com/streetcomplete/StreetComplete) | 86 | 21 | Banner, screenshots, download, FAQ |
| 29 | [guardianproject/haven](https://github.com/guardianproject/haven) | 117 | 10 | Safety app: explains who it is for before anything else |
| 30 | [guardianproject/ripple](https://github.com/guardianproject/ripple) | 23 | 2 | Safety app: short usage guide |
| 31 | [beemdevelopment/Aegis](https://github.com/beemdevelopment/Aegis) | 173 | 19 | Features in groups, screenshots, checksum for downloads |
| 32 | [immich-app/immich](https://github.com/immich-app/immich) | 133 | 7 | Feature table with one column for each platform |
| 33 | [home-assistant/android](https://github.com/home-assistant/android) | 62 | 7 | Points to separate contributor documentation |
| 34 | [termux/termux-app](https://github.com/termux/termux-app) | 291 | 9 | Warns clearly about versions with different signatures |
| 35 | [JetBrains/kotlin](https://github.com/JetBrains/kotlin) | 174 | 5 | Long build section for contributors |
