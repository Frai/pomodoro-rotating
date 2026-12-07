# Bundled alert clips

`app/src/main/res/raw/focus_done.ogg` and `break_over.ogg` are placeholder
spoken alerts generated with eSpeak NG. They are synthetic and a little
robotic; the plan is to let the user record their own clip per phase.

Regenerate them with:

```sh
espeak-ng -v en-us+f3 -s 140 -p 55 -w focus_done.wav "Focus complete. Time for a break."
espeak-ng -v en-us+f3 -s 140 -p 55 -w break_over.wav "Break over. Back to focus."

for n in focus_done break_over; do
  ffmpeg -i $n.wav -ac 1 -ar 22050 \
    -af "loudnorm=I=-16:TP=-1.5:LRA=7,afade=t=in:d=0.02,areverse,afade=t=in:d=0.08,areverse" \
    -c:a libvorbis -q:a 4 app/src/main/res/raw/$n.ogg
done
```

## Who plays the sound

The app plays the alert itself (the user's recording if there is one, else the
bundled clip), not the notification channel. Reasons:

- A channel's sound is fixed at creation, cannot be a file in private storage,
  and Android keeps alarm-stream sounds on the phone speaker.
- With a Bluetooth speaker or headset connected the clip plays as media, routed
  to the Bluetooth device. Without one it plays as an alarm on the phone speaker,
  so Do Not Disturb's "alarms" exception lets it through.

The alert notification still appears (channel `quiet_end`, vibrates). When a
user switches an alert off it posts on `silent_end` and no clip plays.
