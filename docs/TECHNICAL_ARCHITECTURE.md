# Architecture

```text
button, volume keys, tile, timer ──> GuardService ──> SmsSender ──> contacts' phones
                                          │
                       SafetyStore <──────┼──> LiveShare ──> Firestore ──> /live/ page in a browser
                            │
                        AccountSync <──> Firestore
```

## Rules the code follows

- An alert uses only what is on the phone. It never waits for the internet, a login or a map.
- Anything uncertain is shown as uncertain: sent is not delivered, seen is not help on the way, an old position has its age.

## Live map

| Part | Job |
|---|---|
| `LiveLink` | Makes the secret, the document name and the encryption |
| `LiveShare` | One link: upload, answers, end. Keeps trying to delete after an end without internet |
| `LivePace` | Reads every 10 s while moving, every 45 s after 3 minutes in one place |
| `Locator.follow` | One stream of positions for all links |
| `firebase/hosting/live/` | The page. Asks for the latest position every 10 s while it is visible |

1. The phone makes a random secret of 22 characters (131 bits). The link is `/live/#SECRET-N`; N is the contact's number.
2. SHA-256 of the secret gives the document name and, separately, an AES-256-GCM key.
3. Browsers never send the part after `#`. Neither hosting logs nor the database see the key.
4. For a share or timer, the link is texted only after the first upload arrived. If that takes over 8 seconds, texts
   replace it. For an SOS the link is added at once and works as soon as the phone is online.
5. Stopping deletes the document. The rules also refuse it after its end time.

Without internet only the newest position waits; old ones are never queued. After the process is killed, the link continues when
the service comes back.
