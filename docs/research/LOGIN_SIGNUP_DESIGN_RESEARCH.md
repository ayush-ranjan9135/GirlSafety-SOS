# Sign-in and sign-up research

24 and 25 December 2026. **53 real sign-in and sign-up pages** opened in Chrome at phone-like width and looked at one by one, plus **7 Android sign-in screens** in open
source projects. The pages are websites: the same products' Android apps can look different. Nothing was filled in or sent. No design, picture or text was copied.

## What we found and what we did

| Finding | Our decision |
|---|---|
| Nearly all use one column, a small logo and a short heading; "Welcome back" is common | Logo and heading on one line, one sentence below, one column |
| The memorable ones have a picture of their own: Stripe, Discord, Heroku | The town from our home screen. **One more window lights up for every field filled in correctly**, and all of them after signing in |
| Form and picture are separate layers (Shopify, Pinterest, Grammarly) | The form is on its own plain page that overlaps the town |
| One strong button; everything else is quieter | One filled button, one soft button, text links |
| "Forgot password?" sits beside or directly below the password | Directly below the password field |
| An eye symbol shows the password | In every password field |
| Some keep the button inactive until all is filled | Not copied. The button always answers and says what is missing |
| Email first, password later, helps with several sign-in ways | Not copied. We have one way, and two fields fit on one screen |
| Social sign-in is common | Not added: only email and password is set up in Firebase |
| "Remember me" on the web | Not added: the app stays signed in until you sign out |
| Notes sit directly below the field | "At least 8 characters" is there from the start, then four bars and words |
| Terms and privacy are a small line below | A link to our privacy page. No checkbox: the terms are still a draft |

Rules that come from our own app: red is only for emergencies, so weak passwords are amber; SOS never needs an account, so the first start offers **Continue without an account**;
quick exit stays in the corner; everything works with large text, in dark and in three languages.

## The 53 pages

| # | Page | What stands out | What we took from it |
|---|---|---|---|
| 1 | [Stripe](https://dashboard.stripe.com/login) | White card on a colored gradient; was still fading in | A picture of our own carries the brand, the form stays plain |
| 2 | [Discord](https://discord.com/login) | Dark card on a purple night picture, "Welcome back!" | Night picture, and a friendly heading |
| 3 | [Netflix](https://www.netflix.com/login) | Form directly on a dark red picture | Not copied: we keep the form off the picture |
| 4 | [Heroku](https://id.heroku.com/login) | White card on purple, symbols inside the fields | Mail and lock symbols in the fields |
| 5 | [Digitalocean](https://cloud.digitalocean.com/login) | White card on dark; switch between sign in and create | Strong contrast between picture and form |
| 6 | [Shopify](https://accounts.shopify.com/lookup) | White card on a dark page; email first | Light form, dark surroundings |
| 7 | [Auth0](https://auth0.com/signup) | Sign-up card on black, benefit below | One sentence says why an account helps |
| 8 | [Clickup](https://app.clickup.com/login) | Soft gradient above, "Welcome back!" | Color at the top only, form on plain ground |
| 9 | [Todoist](https://app.todoist.com/auth/login) | Large heading on the left, eye symbol | Heading on the left |
| 10 | [Supabase](https://supabase.com/dashboard/sign-in) | "Welcome back" and one line below, "Forgot password?" beside the label | Heading plus one sentence |
| 11 | [Supabase (sign-up)](https://supabase.com/dashboard/sign-up) | Same page as sign-in with other words | Both screens share one layout |
| 12 | [Spotify](https://accounts.spotify.com/en/login) | "Welcome back" in very large letters, dark | Heading large enough to be the first thing seen |
| 13 | [Spotify (sign-up)](https://www.spotify.com/signup) | Says the benefit in the heading | Benefit in the header |
| 14 | [Google](https://accounts.google.com/signin) | Email only, few words | Few words |
| 15 | [Fitbit](https://accounts.fitbit.com/login) | Leads to the Google sign-in | Confirmed: no separate Fitbit form any more |
| 16 | [Microsoft](https://login.live.com/) | Email only, help below the field | Help sits next to the field it belongs to |
| 17 | [Github](https://github.com/login) | Small logo, short form, "Forgot password?" beside the label | Forgot password next to the password |
| 18 | [Linkedin](https://www.linkedin.com/login) | Heading on the left, links under the fields | Order: fields, help, button |
| 19 | [Linkedin (sign-up)](https://www.linkedin.com/signup) | "Show" as a word in the password field | Show and hide the password |
| 20 | [Slack](https://slack.com/signin) | Heading says what to do; one filled button | One filled button per screen |
| 21 | [Asana](https://app.asana.com/-/login) | "Welcome to Asana", one column | One column |
| 22 | [Atlassian](https://id.atlassian.com/login) | Card with small logo, "Welcome back" | Logo stays small |
| 23 | [Trello](https://trello.com/login) | Same page as Atlassian with another logo | Same look for things that belong together |
| 24 | [Notion](https://www.notion.so/login) | Heading in two tones | Second line quieter than the first |
| 25 | [Linear](https://linear.app/login) | Almost empty page, only buttons | Nothing that does not help |
| 26 | [Figma](https://www.figma.com/login) | Short form, link to create an account at the end | Switch link after the main button |
| 27 | [Airbnb](https://www.airbnb.com/login) | One heading, one field, one button | Heading before anything else |
| 28 | [Booking](https://account.booking.com/sign-in) | One sentence says what the account is for | Reason for the account in one sentence |
| 29 | [Dropbox](https://www.dropbox.com/login) | Card with a thin shadow | Clear edge between form and background |
| 30 | [Dropbox (sign-up)](https://www.dropbox.com/register) | Same card, other heading | Same layout for both |
| 31 | [Duolingo](https://www.duolingo.com/log-in) | "Forgot?" inside the password field, large buttons | Large targets |
| 32 | [Dribbble](https://dribbble.com/session/new) | Logo in color, black button | One strong button |
| 33 | [Framer](https://framer.com/login/) | Very small form | Not copied: too small to tap easily |
| 34 | [Grammarly](https://www.grammarly.com/signin) | Page that comes up from below | Our form page overlaps the picture in the same way |
| 35 | [Headspace](https://www.headspace.com/login) | One field, three small pictures with benefits below | Pictures support, they do not lead |
| 36 | [Hubspot](https://app.hubspot.com/login) | Button stays grey until the field is filled | Not copied: a grey button does not say what is missing |
| 37 | [Squarespace](https://login.squarespace.com/) | Button stays grey until filled | Not copied, same reason |
| 38 | [Intercom](https://app.intercom.com/admins/sign_in) | Button stays grey until filled; eye symbol | Not copied, same reason |
| 39 | [Mailchimp](https://login.mailchimp.com/) | Both "forgot" links below the button | Help stays visible |
| 40 | [Miro](https://miro.com/login/) | Short note below the field | Notes below the field |
| 41 | [Miro (sign-up)](https://miro.com/signup/) | "Your canvas is ready" | Friendly words, no pressure |
| 42 | [Railway](https://railway.com/login) | Dark page with one strong button | Same order in the dark version |
| 43 | [Render](https://dashboard.render.com/login) | Eye symbol, forgot link directly below the password | Forgot link directly below the password |
| 44 | [Strava](https://www.strava.com/login) | Mostly covered by a cookie notice | Only the heading could be judged |
| 45 | [Strava (sign-up)](https://www.strava.com/register/free) | Mostly covered by a cookie notice | One line with the benefit under the heading |
| 46 | [Stripe (sign-up)](https://dashboard.stripe.com/register) | Only empty shapes were visible | The layout does not jump while loading; ours stays in place too |
| 47 | [Pinterest](https://www.pinterest.com/login/) | Card on a picture wall; was still loading | Card and picture are separate layers |
| 48 | [Vercel](https://vercel.com/login) | Large heading, black button | Strong main button |
| 49 | [Wise](https://wise.com/login/) | "Welcome back", large fields, eye symbol | Large fields with the label always visible |
| 50 | [Wise (sign-up)](https://wise.com/register/) | One question at a time | Not needed for three fields |
| 51 | [Wix](https://users.wix.com/signin) | Link to sign up directly under the heading | We keep it below the button, away from the fields |
| 52 | [Zendesk](https://www.zendesk.com/login/) | Second button: "New here? Start free trial" | Our second button: "New here? Create an account" |
| 53 | [Zoom](https://zoom.us/signin) | Drawing above the form | Picture above the form, as in ours |

## Android sign-in screens

Read in parts (layout and the code around the button), not whole projects.

| Project | What we took from it |
|---|---|
| [tuskyapp/Tusky](https://github.com/tuskyapp/Tusky/blob/HEAD/app/src/main/res/layout/activity_login.xml) | Whole form scrolls; round progress sign below it |
| [immich-app/immich](https://github.com/immich-app/immich/blob/HEAD/mobile/lib/widgets/forms/login/login_form.dart) | Tells apart an empty address, a server error and a wrong password |
| [firebase/FirebaseUI-Android](https://github.com/firebase/FirebaseUI-Android/blob/HEAD/auth/src/main/java/com/firebase/ui/auth/ui/screens/email/SignInUI.kt) | Form scrolls, fields are inactive while loading, password can be shown |
| [ankidroid/Anki-Android](https://github.com/ankidroid/Anki-Android/blob/HEAD/AnkiDroid/src/main/java/com/ichi2/anki/account/LoginFragment.kt) | Works with autofill; error at the field it belongs to; hides the logo when space is short |
| [openfoodfacts/openfoodfacts-androidapp](https://github.com/openfoodfacts/openfoodfacts-androidapp/blob/HEAD/app/src/main/res/layout/activity_login.xml) | Password can be shown; form scrolls |
| [organicmaps/organicmaps](https://github.com/organicmaps/organicmaps/blob/HEAD/android/app/src/main/res/layout/common_login_form.xml) | Autofill hints for email and password; one place for errors |
| [pixelfed/pixelfed-rn](https://github.com/pixelfed/pixelfed-rn/blob/HEAD/src/app/%28public%29/login.tsx) | Shows a loading state until the account is known |

## Could not be opened

Blocked, bot check or empty page. Not worked around and not counted: Apple, Airtable, Bitwarden, Calm, Canva, Cloudflare, CodePen, Coinbase, Evernote, Garmin, GitHub sign-up, GitLab,
Khan Academy, Life360, Lyft, Medium, monday.com, Netlify, PayPal, PostHog, Proton, Quora, Reddit, Replit, Revolut, Sentry, Slack sign-up, Twitch, Uber, Udemy, Webflow, WordPress.
Coursera only showed its home page.
