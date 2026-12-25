# Introduction video

What was delivered: **a real video file**, `app/src/main/res/raw/intro.mp4`. 81.5 seconds, 720 x 896, 30 pictures a second, H.264 and AAC, 4.9 MB. It is stored in the app, so it
needs no internet. It is an animation drawn by our own script, not a recording of a phone.

- **No words in the video.** The captions are app texts below it, so one file serves all three languages, large text and screen readers.
- **No spoken voice.** There is quiet music, made by the same script. It starts without sound.
- **If a phone cannot play it**, the same eight parts become a guide to read.

## Storyboard

| Part | From | Picture | Caption (English title) |
|---|---|---|---|
| 1 | 0:00 | Logo above the town at night, first windows light up | Meet Girls Safety |
| 2 | 0:09 | Finger taps SOS, countdown, messages fly out. Then five presses of Volume Up | SOS in one tap |
| 3 | 0:25 | Four people are added, the first gets a star | Choose your people |
| 4 | 0:33 | A place moves on two phones, the other person confirms | Share where you are |
| 5 | 0:44 | A way home, "arrived" is tapped, two people are told | Tell them you arrived |
| 6 | 0:52 | A timer runs out, the app asks, no answer, messages go out | A timer that asks if you are safe |
| 7 | 1:02 | One check for sent, two for delivered, then "I'm safe" | See who was reached |
| 8 | 1:13 | People around the logo, all windows light up | Your safety. Your circle. Your peace of mind. |

The full texts are `intro_0` to `intro_7_text` in `strings.xml`. The download version has its own text for part 2, because volume keys work differently there.
The video shows only what the app does. "Trusted circle" with accounts for contacts, route tracking and calling the police do not exist, so they are not in it. Part 7 says so for the police.
The map in the picture is a drawing: the live map opens in a browser.

## When it appears

| Situation | What happens |
|---|---|
| New installation | Welcome screen: watch, skip, or call 112 |
| Skipped | Sign-in, never shown by itself again |
| Watched to the end | "Get started" opens sign-up, never shown by itself again |
| Closed in the middle | Next start: welcome screen with "Continue introduction" |
| App already in use before this version | Never shown by itself |
| Signing out or using another account | Not shown again: it is remembered for the phone, not for the account |
| "Erase app data" | Starts again like a new installation |
| Settings, "Watch app introduction" | Plays and closes, changes nothing |

It is remembered in the app's own settings file as `intro_done` and `intro_scene`. Neither is uploaded.

## Changing it

You need Node.js and Google Chrome, nothing else.

```bash
node tools/intro-video/build.mjs 3,12.5,40   # pictures of these seconds, into intro-preview.png
node tools/intro-video/build.mjs             # the video, about half a minute
```

`scenes.js` draws, `encode.js` makes music and file. If the times of the parts change, change `IntroScenes.java` too. `IntroTest` fails when they differ.
