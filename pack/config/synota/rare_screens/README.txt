Synota Rare Title Screen Scare (FNaF-Style Easter Egg)
=======================================================

Drop staring screen images (.png, .jpg, or .jpeg) into this folder — for example:
  - bonnie.png
  - foxy.png
  - springtrap.png

Optional audio (.ogg or .wav):
  - Drop a single shared clip (e.g., scare.ogg or scare.wav) to play for any image, OR
  - Match an image's base name (e.g., bonnie.ogg for bonnie.png) to give each screen its own sound.
  - Note: If you have an .mp3, convert it to .ogg or .wav first (ffmpeg -i scare.mp3 scare.ogg).

Config (config.json):
  - one_in_chance: 100 (1% chance on launch / returning to the title screen from a world)
  - duration_seconds: 10.0 (how long the stare screen holds before cutting to the Title Screen)
  - audio_delay_seconds: 1.05 (silence delay before the 8.97s audio kicks in, finishing right at 10s)
  - volume: 0.9 (scaled by Minecraft's Master volume)
  - creepy_static_effect: true (subtle FNaF CRT scanlines + split-second frame twitch)
  - trigger_on_return_to_title: true (also rolls when disconnecting back to the Title Screen)

Quick preview:
  Press Ctrl + Shift + F9 while on the Title Screen to test your images and audio immediately!
