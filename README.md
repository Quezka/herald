# Herald

Herald is an Android app that phones people for you. You say who to call and what to tell them
("call mum, tell her I'll be running late"), and an AI assistant running entirely on your phone
places a normal phone call from your number, introduces itself as an AI, delivers the message,
answers simple questions about it and hangs up. You get a notification with a short summary,
and every call is kept with its full transcript.

Built for a Pixel 9 (Gemini Nano on device), works on any Android 8+ phone with a Gemma model file.

## How it works

1. **Ask.** Type a contact (name from your address book, or a number) and the message, or ask
   Gemini, share a text, or open a `herald://` link.
2. **Confirm.** By default Herald shows who it will call and asks you to confirm (Settings can turn this off).
3. **Call.** Herald dials a normal cellular call and switches it to the loudspeaker.
4. **Talk.** When the other person answers ("Pronto?"), or after 8 seconds, the assistant says it is an AI
   speaking for you, then delivers the message. It listens with on-device speech recognition, thinks
   with the on-device model and answers with text-to-speech, for at most 6 turns or 3 minutes.
5. **Report.** After the call you get a summary notification; History keeps the transcript.

During the call you can press **Take over** (the assistant stops, the call stays up and the
loudspeaker turns off) or **Hang up**.

## Limits — please read

- **Loudspeaker only.** Android does not let normal apps send audio into a phone call or read the
  call audio. Herald therefore plays its voice on the loudspeaker and listens through the microphone,
  like a person holding the phone on speaker. Use it **in a quiet room**, with the phone on a table.
  Echo or background noise can confuse the speech recognition.
- **Answer detection is a guess.** Android only reports "off hook" when an outgoing call is dialled,
  not when it is answered. Herald waits for the first words or 8 seconds, so on a long ring it may
  start talking before the other person picks up.
- **The assistant always says it is an AI**, in its first sentence, and confirms it if asked
  (EU AI Act transparency rules). It is told never to promise anything you did not write.
- **On-device only.** No server, no account. The model is Gemini Nano (through Android AICore, on
  supported phones such as the Pixel 9) or a Gemma `.task` file you import in Settings
  (for example `gemma3-1b-it-int4.task` or `gemma-3n-E2B-it-int4.task`).
- Herald does not need root and does not replace your phone app.

## Asking Gemini

On Android 16 or later Herald exposes two app functions that Gemini can call:

- `callContact(contactName, message)` — "Hey Google, call Mum with Herald and tell her I'll be late"
- `callNumber(number, message)` — "Call +39 333 123 4567 with Herald and say the parcel is at the door"

With "Confirm before calling" on (the default), Herald shows a notification and you confirm on the phone.

Other ways in:

- Share any text with Herald: `chiama mamma, dille che arrivo tardi` / `call mum and tell her I'm late`.
- Open a link: `herald://call?to=Mamma&msg=arrivo%20tardi`.
- Long-press the app icon → **New call**.

## Permissions

Phone (place, end and follow calls), microphone, contacts, notifications. Everything stays on the phone.

## Building

```
./gradlew --max-workers=2 assembleDebug testDebugUnitTest
```

Needs JDK 17+ and the Android SDK platform 37.

## License

GPL-3.0, see `LICENSE`.
