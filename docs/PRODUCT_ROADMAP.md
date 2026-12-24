# Roadmap

One milestone is finished and tested before the next one starts. Details per feature: [FEATURE_STATUS.md](FEATURE_STATUS.md).

| # | Milestone | State | Next |
|---|---|---|---|
| 1 | Core emergency system | Built. Real-phone tests open | Deploy, then test on phones |
| 2 | Live location | Live map built. Trusted Circle open | Trusted Circle needs a decision, see below |
| 3 | Journey protection | Built. Real-phone tests open | Test on phones |
| 4 | Personal safety tools | Built. Real-phone tests open | Test Voice SOS on several phones |
| 5 | Wider ecosystem | Widget, recording, nearby list, medical details, Hinglish built. Community reports and watch app left out | Test on phones; decide points 2, 4 and 5 below |
| 6 | Production readiness | Security and dependency review, database and account tests, release build run on an emulator, deletion page, policy builder done | Needs the owner: application ID, signing key, Firebase login, policy details, phone tests |

## Decisions needed

1. **Trusted Circle.** Alerts between app users need push messages, which need Cloud Functions and Firebase's pay-as-you-go plan.
   Without it, circles can only update while the app is open.
2. **Community reports and safety maps.** They need people who moderate every day. Without them, false reports can harm
   someone. Recommendation: leave out until there is a moderator.
3. **Voice SOS.** Listening in the background needs a permanent microphone notification, battery, and an offline speech model.
   **Decided:** it listens only while the app is open or a timer or journey runs.
4. **Sound recording.** Built, but recording laws differ by place. Get legal advice before release.
5. **Watch app.** Worth it only if somebody can test it on a Wear OS watch.
6. **Nearby list.** It uses a public OpenStreetMap service meant for light use. Before a large release, run an own server or pay for one.
