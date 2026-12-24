# API

There is no server of our own. The app uses the Firebase SDKs. The two web pages call these public Firebase addresses.

| Page | Call | Purpose |
|---|---|---|
| `/account/`, `/live/` | `GET /__/firebase/init.json` | The project's public settings |
| `/account/` | `POST identitytoolkit.googleapis.com/v1/accounts:resetPassword` | Check a reset code, set a password |
| `/live/` | `GET firestore.googleapis.com/v1/projects/{p}/databases/(default)/documents/liveShares/{id}` | Latest position. 403 or 404: ended, expired or never existed |
| `/live/` | `POST .../documents:commit` creating `liveShares/{id}/seen/{n}` | "I have seen this". 409: already pressed |
| `/live/` | `GET tile.openstreetmap.org/{z}/{x}/{y}.png` | Map pictures |

The app itself asks one more service, only from the list in Nearby help and only after the user agreed:
`POST overpass-api.de/api/interpreter` with the kind of place and the position rounded to 0.01 degrees. It is meant for light use too;
the address is in `data/Places.java`.

OpenStreetMap's public tiles are meant for light use. Before a large release, switch to a paid tile provider: one address in
`firebase/hosting/live/map.js` and one in `firebase.json`.
