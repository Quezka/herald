# Changelog

## [0.1.2] - 2026-12-16

- **Calls no longer end as "no answer" right after dialling:** Herald could mistake the start of a call for its end and go silent.
- **Waits while the phone rings:** Herald starts talking when it hears a voice. If it doesn't notice that they picked up, tap the new **They answered** button.
- **No longer talks over the ringing tone:** Herald could take the ringing for a voice and start its introduction before anyone picked up.
- **Keeps listening for the whole call:** turning the phone or coming back to Herald during a call could leave it unable to hear the other person.
- **Understands the other person even if your phone is in another language:** Herald now checks that the offline speech data for the call language is on the phone, and downloads it for you if it isn't.

## [0.1.1] - 2026-12-16

- **Gemini Nano works on supported phones:** Settings said it wasn't available even on phones that support it, such as the Pixel 9. If it still can't start, Settings now shows the reason.

## [0.1.0] - 2026-12-14

First release.

- **An AI that phones people for you:** say who to call and what to tell them, and Herald places a normal call from your number on the loudspeaker, says it is an AI speaking for you, delivers the message, answers simple questions about it and hangs up.
- **Runs entirely on your phone:** Gemini Nano on supported phones (such as the Pixel 9), or a Gemma model file you import in Settings, run on the GPU with the CPU as a fallback. No server, no account.
- **Ask Gemini:** on Android 16 or later, Gemini can start a call through Herald ("call Mum with Herald and tell her I'll be late"). You can also share a text with Herald, open a `herald://` link, or long-press the app icon.
- **You stay in control:** Herald asks you to confirm before calling (you can turn this off), and during the call you can take over or hang up.
- **History:** after each call you get a short summary notification, and every call is kept with its full transcript.
- In Italian and English.
