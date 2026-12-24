# Research behind version 2

Collected on 23 December 2026. **10 pages were opened and read, plus Android's
`SmsUsageMonitor` source code. The other 110 were reviewed only through
search results and their summaries**, so treat them as leads, not as full reviews. Most apps were not installed or
used hands-on. Behance and Awwwards returned nothing usable; Mobbin and Dribbble returned one page each.

## What changed the product

| Finding | What the app does about it |
|---|---|
| NNEDV testing found safety apps that sent the wrong location, or nothing at all | Real send and delivery status per person, retries, and a test text |
| UK and US police reported floods of accidental SOS calls from phone buttons | 5-second countdown with a large Cancel; volume key SOS needs 5 presses, each less than 2 seconds after the last, and has its own 3-second countdown |
| Google and Apple both use a countdown and share location with contacts afterwards | Same model, adjustable from 0 to 10 seconds |
| Google Safety Check gives 60 seconds to answer before alerting contacts | The check-in timer starts with the same 60 seconds; the user can choose up to 15 minutes |
| A study of India's panic-button mandate found a button alone does little | Check-in timers, fake call, helplines and a safety guide for before and after |
| Under stress people read less and rely on fast, simple judgement | One dominant action per screen, short sentences, red used only for SOS |
| NNEDV advises letting people type contacts instead of reading the address book | No contacts permission; the system picker shares one number |
| GOV.UK research: people expect quick exit to clear their history | Quick exit on almost every screen, and the guide says plainly that it clears nothing |
| WhatsApp and Google Maps limit sharing to a chosen time | Shares always have an end time and a Stop button |
| Naming the reason for a permission raises acceptance | Reasons are shown before Android asks |
| Android's `SmsUsageMonitor` holds an app's texts after 30 SMS parts in one minute | Texts to long contact lists are spaced out to stay under it |
| Phone makers stop background apps to save battery | Foreground service, a backup system alarm, and a battery check on the SOS check screen |

## Decided against

- **Area safety scores and community reports.** They need moderation and verification that a small team cannot
  promise, and an unverified "safe" label can hurt someone. The app links to official complaint sites instead.
- **Hidden audio or video recording.** Consent and legal risk, and hard to defend under Play policy.
  What the app has is sound recording that the user starts, with a visible notification.
- **A live map for contacts.** Decided against at first, because it needs a hosted page and a backend. Added on
  24 December 2026 as an optional extra; location texts still work without either.

## Pages read

1. [Google Play: target API level](https://support.google.com/googleplay/android-developer/answer/11926878)
2. [Google Play: SMS and Call Log permissions](https://support.google.com/googleplay/android-developer/answer/10208820)
3. [Google Play: AccessibilityService API](https://support.google.com/googleplay/android-developer/answer/10964491)
4. [Android: foreground service background-start limits](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)
5. [Android 14: exact alarms](https://developer.android.com/about/versions/14/changes/schedule-exact-alarms)
6. [Android 16: behaviour changes](https://developer.android.com/about/versions/16/behavior-changes-16)
7. [National Commission for Women: helplines](https://www.ncw.gov.in/other-useful-helplines/)
8. [Android: SmsManager reference (part of the page)](https://developer.android.com/reference/android/telephony/SmsManager)
9. [Google Play: background location](https://support.google.com/googleplay/android-developer/answer/9799150)
10. [Google Play: account deletion](https://support.google.com/googleplay/android-developer/answer/13327111)

## Seen through search results

### Safety products and SOS features

11. <https://support.google.com/pixelphone/answer/7055029>
12. <https://support.google.com/android/answer/9319337>
13. <https://android.com/articles/personal-safety-app>
14. <https://support.google.com/googlepixelwatch/answer/12663810>
15. <https://blog.google/products/pixel/google-pixel-phone-watch-safety-features/>
16. <https://www.apple.com/legal/privacy/data/en/safety-features/>
17. <https://support.apple.com/102262>
18. <https://support.apple.com/en-kz/guide/iphone/iph3c99374c/16.0/ios>
19. <https://support.apple.com/en-mt/guide/personal-safety/ips56b5bc469/web>
20. <https://proprivacy.com/privacy-service/comparison/security-apps-for-women>
21. <https://abc7news.com/apps-for-the-worst-case-scenario-if-youre-attacked/5301977/>
22. <https://www.techsafety.org/bsafe>
23. <https://www.bedsider.org/features/923-safer-travels-5-personal-safety-apps-worth-knowing-about>
24. <https://www.top10.com/personal-safety-apps>
25. <https://www.noonlight.com/press/which-safety-app-should-you-trust-for-personal-protection>
26. <https://www.techlicious.com/tip/free-personal-safety-apps/>
27. <https://techradar.com/news/software/applications/personal-safety-apps-for-staying-safe-1188542>
28. <https://www.inkl.com/news/7-safety-apps-that-give-a-false-sense-of-security>
29. <https://appleinsider.com/inside/ios/best/the-best-personal-safety-apps-for-your-iphone>
30. <https://apps.apple.com/in/app/my-safetipin/id1086977783>
31. <https://en.wikipedia.org/wiki/Safetipin>
32. <https://www.gender.ed.ac.uk/node/1455>
33. <https://thebetterindia.com/22908/app-helps-decide-safest-route-home/amp>
34. <https://yourstory.com/2014/11/app-fridays-safetipin>

### Accidental alerts

35. <https://www.phonearena.com/news/android-phones-accidentally-call-911_id147145>
36. <https://androidauthority.com/uk-warning-android-users-emergency-sos-3337575>
37. <https://www.androidcentral.com/apps-software/androids-emergency-sos-feature-causes-a-spike-in-accidental-999-calls>
38. <https://9to5google.com/2023/10/23/android-emergency-sos-accidental-calls-fix/>
39. <https://thenextweb.com/news/uk-police-report-epidemic-android-false-emergency-calls>
40. <https://www.cbsnews.com/minnesota/news/android-update-accidental-911-calls-anoka-county/>
41. <https://www.pandasecurity.com/en/mediacenter/android-sos-feature-problems/>

### Research and survivor safety

42. <https://par.nsf.gov/servlets/purl/10463397>
43. <https://par.nsf.gov/servlets/purl/10284322>
44. <https://unpaywall.org/10.1145%2F3025453.3025532>
45. <https://hg.gatech.edu/node/592143>
46. <https://www.dur.ac.uk/media/durham-university/departments-/sociology/Research-Briefing-12---Protecting-Womens-Safety.pdf>
47. <https://ir.uitm.edu.my/63267/1/63267.pdf>
48. <https://advancesinsocialwork.indianapolis.iu.edu/index.php/advancesinsocialwork/article/download/22526/23014/39868>
49. <https://techsafety.org/blog/2017/8/30/so-you-wanna-build-an-app-safety-first>
50. <https://techsafety.org/blog/2017/8/23/so-you-wanna-build-an-app-know-your-audience>
51. <https://www.techsafety.org/for-technologists>
52. <https://www.techsafety.org/blog/2017/9/6/so-you-wanna-build-an-app-app-security>
53. <https://techsafety.org/choosingapps>
54. <https://design-system.service.gov.uk/patterns/exit-a-page-quickly>
55. <https://design-system.service.gov.uk/components/exit-this-page>
56. <https://mojdigital.blog.gov.uk/2023/11/01/trauma-informed-design-how-we-worked-together-to-develop-exit-this-page/>
57. <https://www.repository.cam.ac.uk/items/54697c87-951e-4e11-af7c-653c2fda396e>
58. <https://designsystem.gov.scot/components/hide-this-page>
59. <https://designsystem.nsw.gov.au/components/quick-exit>
60. <https://medium.com/the-trauma-informed-design-blog/a-deep-dive-in-the-exit-this-page-button-39f991553930>

### India helplines

61. <https://www.myscheme.gov.in/schemes/whl-181>
62. <https://incredibleindia.gov.in/en/emergency>
63. <https://delhipolice.gov.in/telephonedirectory>
64. <https://www.thequint.com/news/india/emergency-helpline-number-police-fire-traffic-ambulance-health-women-safety>
65. <https://homegrown.co.in/homegrown-voices/a-complete-list-of-emergency-helpline-numbers-all-over-india>
66. <https://en.wikipedia.org/wiki/108_(emergency_telephone_number)>

### Stress, accessibility and platform design

67. <https://smashingmagazine.com/2025/11/designing-for-stress-emergency/>
68. <https://uxmatters.com/mt/archives/2025/03/ux-design-for-crisis-situations-lessons-from-the-los-angeles-wildfires.php>
69. <https://smart-interface-design-patterns.com/articles/stress/>
70. <https://medium.com/net-magazine/designing-for-crisis-9cab10b4c519>
71. <https://developer.android.com/design/ui/mobile/guides/foundations/accessibility>
72. <https://support.google.com/accessibility/android/answer/7101858>
73. <https://codelabs.developers.google.com/color-contrast-accessibility>
74. <https://developer.android.com/guide/topics/ui/accessibility/apps>
75. <https://www.sap.com/design-system/fiori-design-android/v26-4/foundations/accessibility>
76. <https://developer.apple.com/design/human-interface-guidelines/privacy.md>
77. <https://developer.apple.com/design/human-interface-guidelines/onboarding.md>
78. <https://developer.apple.com/design/human-interface-guidelines/buttons.md>
79. <https://developer.apple.com/design/human-interface-guidelines/accessibility.md>

### Onboarding and permissions

80. <https://www.nngroup.com/articles/permission-requests/>
81. <https://www.nngroup.com/videos/app-permission-requests/>
82. <https://developer.android.com/design/ui/mobile/guides/patterns/onboarding>
83. <https://mobbin.com/blog/the-long-onboarding-a-study-of-1-460-flows.md>
84. <https://www.appcues.com/blog/mobile-permission-priming>
85. <https://www.toptal.com/designers/ux/user-onboarding-best-practices>

### Trust in fintech and health interfaces, visual references

86. <https://www.mindtheproduct.com/ux-that-builds-trust-what-top-fintechs-get-right/>
87. <https://eleken.co/blog-posts/fintech-ux-best-practices>
88. <https://www.toptal.com/designers/ux/mastering-fintech-ux-case-study>
89. <https://shakuro.com/blog/using-design-practices-to-build-better-personal-finance-apps>
90. <https://uxplanet.org/the-practical-guide-to-designing-great-fintech-apps-ee0340c52dfb>
91. <https://www.ramotion.com/blog/fintech-dashboard-design-examples/>
92. <https://hank0811.github.io/Portfolio/Frabe.html>
93. <https://app.uxcel.com/showcase/rupa-uiux-case-study-on-womens-safety-app-869>
94. <https://dribbble.com/shots/14298811-Safexti-app-design-to-protect-women-s-safety>
95. <https://www.jamesdysonaward.org/en-US/2025/project/her-journey>
96. <https://www.uu.nl/en/news/designing-with-emotion-what-safety-app-asap-teaches-us-about-innovation>
97. <https://medium.com/@linpeiwun/safe-alone-app-cbcfb27b518c>

### Location sharing

98. <https://faq.whatsapp.com/6780014865351544/>
99. <https://blog.whatsapp.com/share-your-live-location>
100. <https://support.google.com/maps/answer/7326816>
101. <https://www.techradar.com/how-to/how-to-share-live-location-in-whatsapp>
102. <https://9to5google.com/2017/10/17/whatsapp-live-location-sharing/>

### Engineering, security and policy

103. <https://support.google.com/googleplay/android-developer/answer/9047303>
104. <https://support.google.com/googleplay/android-developer/answer/9214102>
105. <https://support.google.com/googleplay/android-developer/answer/16909972>
106. <https://support.google.com/googleplay/android-developer/answer/13986130>
107. <https://android-developers.googleblog.com/2023/04/giving-people-more-control-over-their-data.html>
108. <https://android-developers.googleblog.com/2021/07/announcing-policy-updates-to-bolster.html>
109. <https://developer.android.com/about/versions/14/changes/fgs-types-required>
110. <https://developer.android.com/about/versions/12/foreground-services>
111. <https://developer.android.com/training/scheduling/alarms>
112. <https://developer.android.com/training/monitoring-device-state/doze-standby.html>
113. <https://dontkillmyapp.com/samsung>
114. <https://issuetracker.google.com/issues/179644471>
115. <https://firebase.google.com/docs/rules/rules-and-auth>
116. <https://firebase.google.com/docs/firestore/security/insecure-rules>
117. <https://firebase.google.com/docs/rules/basics>
118. <https://developer.android.com/privacy-and-security/risks/backup-best-practices>
119. <https://developer.android.com/privacy-and-security/risks/log-info-disclosure>
120. <https://cheatsheetseries.owasp.org/cheatsheets/Mobile_Application_Security_Cheat_Sheet.html>


## Visual redesign, 24 December 2026

Eight searches, reviewed **only through result summaries**. No page was opened, no app was used hands-on. The brief asked
for 1000 references; that was not done.

| Finding | What the app does about it |
|---|---|
| Material 3 Expressive recommends a few strong "hero moments" over decoration everywhere ([Android](https://developer.android.com/design/ui/wear/guides/get-started/apply)) | One signature picture on Home, calm lists elsewhere |
| A women's safety case study found one-tap SOS (91%), nearby safe places (84%) and helplines (79%) most wanted ([Frabe](https://hank0811.github.io/Portfolio/Frabe.html)) | SOS, 112, siren and fake call at the top of Home; nearby help and helplines one tab away |
| Another chose dark screens because a bright one draws attention at night ([Safely](https://catelynbu.github.io/catelyn-portfolio/projects/safely/safely.html)) | The upper half of Home is dark in both themes |
| Airbnb and others are bringing depth back ([Bloomberg](https://www.bloomberg.com/news/articles/2025-06-13/apple-airbnb-ditch-flat-app-icons-for-new-3d-ui-design)) | A domed SOS button, tinted shadows, layered town |
| Haptics should be sparse and use system constants ([Android](https://developer.android.com/develop/ui/views/haptics/haptics-principles)) | Only the SOS press, sorting and finished practice; the countdown keeps its own vibration |
| Automatic motion over five seconds needs a way to stop it ([WCAG 2.2.2](https://www.w3.org/WAI/WCAG22/Understanding/pause-stop-hide)) | "Less motion" in Settings |
