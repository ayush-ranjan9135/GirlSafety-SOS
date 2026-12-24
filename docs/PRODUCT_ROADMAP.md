# Roadmap

One milestone is finished and tested before the next one starts. Details per feature: [FEATURE_STATUS.md](FEATURE_STATUS.md).

| # | Milestone | State | Next |
|---|---|---|---|
| 1 | Core emergency system | Built. Real-phone tests open | Deploy, then test on phones |
| 2 | Live location | Live map built. Trusted Circle open | Trusted Circle needs a decision, see below |
| 3 | Journey protection | Check-in timer with live map works | Destination, longer grace period, "unconfirmed arrival" wording |
| 4 | Personal safety tools | Fake call, siren, flashlight work | Low battery text, caller picture and ringtone |
| 5 | Wider ecosystem | Hindi, medical details work | Home screen widget, evidence recording |
| 6 | Production readiness | Security review started | Application ID, signing, store declarations |

## Decisions needed

1. **Trusted Circle.** Alerts between app users need push messages, which need Cloud Functions and Firebase's pay-as-you-go plan.
   Without it, circles can only update while the app is open.
2. **Community reports and safety maps.** They need people who moderate every day. Without them, false reports can harm
   someone. Recommendation: leave out until there is a moderator.
3. **Voice SOS.** Listening in the background needs a permanent microphone notification, battery, and an offline speech model.
   Recommendation: build it only for the time the app is open or a timer is running.
4. **Evidence recording.** Recording laws differ by place. Get advice before release.
