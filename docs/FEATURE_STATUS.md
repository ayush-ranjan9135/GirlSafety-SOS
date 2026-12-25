# Feature status

**Built** means in the app and covered by tests on the computer. Nothing here has been confirmed on a real phone since the change
to five presses.

| Feature | Status | Notes |
|---|---|---|
| Five volume presses, SOS button, one shared engine | Built | Not possible with the screen fully off or after a force stop |
| Personal alert texts, condition, own words | Built | |
| Send and delivery status, retries, no duplicates | Built | "Delivered" only when the network says so |
| "I have seen this" from contacts | **New**, built | Needs the live map to be on for SOS |
| SOS history | Built | Without places, on purpose. Now with how many people have seen it |
| Share by SMS for a chosen time | Built | |
| Choose who gets a share, own end time | **New**, built | Up to 12 hours |
| Live map link in a browser | **New**, built, page is live | Needs an account. Not yet tried with the live project |
| Live map in SOS | **New**, built | Off until turned on in Settings |
| Live map in a check-in timer | **New**, built | Continues if the check-in is missed |
| Share the link by WhatsApp or another app | **New**, built | |
| Map inside the app | Partly | "See what they see" opens the same page in the browser |
| Trusted Circle, invitations | Not started | Needs Cloud Functions, see roadmap |
| Journey Guardian | **New**, built | Destination, chosen contacts, questions on the way, unconfirmed arrival. Progress is by time only: no route, distance or traffic |
| Safety timer | Built | **New:** pause (30 minutes at most), cancel, time to answer, SOS or a calmer text |
| Fake call | Built | **New:** picture (circle or full screen) and ringtone |
| Siren, flashlight | Built | **New:** flashing screen, once a second |
| Voice SOS | **New**, built | Android 12+ with on-device recognition. Not tested with a real microphone |
| Sound recording | **New**, built | Started by hand only, encrypted, up to 1 hour, on this phone only. Play, save a copy, delete. No video and no cloud backup. Made and played on an emulator, not yet on a real phone |
| Nearby help | **New**, mostly | List with distance, phone number, directions and date of the last map change, from OpenStreetMap. The maps app is still one tap away. No map drawn in the app and no free-text search. Few women's centres are in the map: one within 25 km of central Delhi |
| Community reports | **Not built, on purpose** | Needs somebody who moderates every day, see roadmap |
| Low battery text | **New**, built | Off by default. Once per journey, timer or share that contacts know about |
| English, Hindi, Hinglish | Built, Hinglish is **new** | Machine-written, not yet read by a fluent speaker. Alert texts and the live page are in English |
| Medical details | Built | **New:** allergies, what helpers should know, and choosing which contacts get them. Only sent if turned on |
| Quick Settings tile, app shortcut | Built | |
| Home screen widget | **New**, built | SOS button and what is running. At least 3 seconds to cancel. The live map state is not shown |
| Wearable | Not built | Needs a separate watch app and a real watch to test on |
| Account deletion on the web | **New**, built, page is live | Required by Google Play |
| Welcome screen and introduction video | **New**, built | [How it works](INTRO_VIDEO.md). No spoken voice |
| Sign-in and sign-up design | **New**, built | Email and password only |
| Account sync, sign-out, reset email | Built | Reset page is live; the new email is finished but **Firebase blocks changing it**, see setup |
