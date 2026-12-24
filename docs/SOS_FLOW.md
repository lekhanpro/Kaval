# SOS Flow

```text
User holds SOS
3-second countdown, which the user can cancel
Incident and emergency session are saved on the phone
Emergency screen opens
At the same time, with the permissions already granted:
  - SMS alert to every trusted contact with a usable number
  - live location session and foreground service, when configured
  - local audio recording, when enabled
  - a fresh location fix; contacts get a follow-up SMS if the first one had none
Missing SMS or microphone permission is asked for now, without stopping the above
User ends SOS by holding the end control for three seconds
Contacts get a safe message, live sharing ends, records are marked completed
```

Demo Mode is on by default. In Demo Mode no SMS is sent and nothing is shared or recorded.

With Demo Mode off, SOS sends **real SMS messages** to the trusted contacts. Kaval never places a call or contacts an
emergency service by itself: "Call 112" opens the phone app.

An emergency stays active until the user ends it. If Android closes the app, opening Kaval again returns to the
emergency and reconnects live tracking.

## SMS status

| Status | What it proves |
|---|---|
| Queued | Kaval handed the message to Android. |
| Sent | The network accepted every part of the message. |
| Delivered | The carrier confirmed every part with a delivery report. Not every carrier sends these. |
| Not delivered | The carrier reported a permanent failure. |
| Delivery unknown | A report arrived that does not prove delivery. |
| Failed | At least one part could not be sent. |
