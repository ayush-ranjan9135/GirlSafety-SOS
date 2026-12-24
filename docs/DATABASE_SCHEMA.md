# Database

Cloud Firestore. Rules: `firestore.rules`. Everything not listed is refused.

## emergencyContacts/{uid}

One document per account. Only that user can read or write it.

| Field | Type | |
|---|---|---|
| userId | string | Same as the document name |
| contacts | list of strings | Numbers, read by version 1. At most 100 |
| people | list of maps | id, name, phone, relationship, isPrimary, createdAt, updatedAt |
| settings | map | At most 30. New: `live_sos`, `live_link`, `timer_grace`, `timer_sos`, `journey_grace`, `journey_sos`, `journey_checks`, `battery_text`, `allergies`, `instructions`, `medical_people` (contact IDs). Sound recordings are never uploaded. Voice SOS settings and the fake call picture and ringtone stay on the phone. The start and destination of a journey are never uploaded |
| history | list of maps | time, source, cancelled, reached, total, **seen**. At most 20 |
| updatedAt | timestamp | |

## liveShares/{id}

One per live map link. The name is 32 hex digits made from the link's secret.

| Field | Type | |
|---|---|---|
| owner | string | uid |
| data | string | Encrypted: name, sos, battery, lat, lng, accuracy, age |
| expiresAt | timestamp | At most 25 hours ahead |
| updatedAt | timestamp | Set by the server |

Read: anyone who knows the name, until `expiresAt`. Listing: nobody. Write and delete: the owner.

## liveShares/{id}/seen/{0-99}

| Field | Type | |
|---|---|---|
| at | timestamp | When this contact pressed "I have seen this" |

Created once by whoever has the link, never changed. Read by the owner. These small records can remain after the link was deleted;
they hold only a time.
