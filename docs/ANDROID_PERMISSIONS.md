# Permissions

The live map, widget and nearby list added none. Voice SOS added the microphone, asked for only when the user turns it on.

| Permission | Why | If refused |
|---|---|---|
| SEND_SMS | Alerts, shares, test texts | Alert opens in the messages app, filled in |
| ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION | Position in alerts and on the live map | Alerts go out without a place; timers cannot start |
| POST_NOTIFICATIONS | Running SOS, "Are you safe?" | SOS still works |
| FOREGROUND_SERVICE, FOREGROUND_SERVICE_LOCATION | Keeps SOS, timer, share and live map running | Granted by Android |
| INTERNET, ACCESS_NETWORK_STATE | Account, live map, nearby list | Granted by Android |
| RECORD_AUDIO, FOREGROUND_SERVICE_MICROPHONE | Voice SOS (optional): hears the phrase while the app is open or a timer or journey runs. Understood on the phone, never recorded. Sound recording (optional): only after the user presses Record | Both stay off; everything else works |
| WAKE_LOCK, VIBRATE, RECEIVE_BOOT_COMPLETED | Timers, countdown, reminder after a restart | Granted by Android |
| READ_PHONE_STATE | Android 8.0 only, needed there to send SMS | |
| Accessibility service (optional) | Counts Volume Up presses in other apps | Volume keys work only inside the app |

Not requested: background location, contacts, calls, reading SMS, camera, storage. The caller picture and ringtone come from system pickers.
