# UmmBrella

A small Android app (Android 8+) that tells you whether you need an umbrella today.

- YES / MAYBE / NO for the rest of the day, comparing several weather models from [Open-Meteo](https://open-meteo.com/)
- Shows what kind of weather it is: clear, cloudy, fog, drizzle, rain, freezing rain, snow, thunderstorm, hail or blizzard
- A list with your current location and any places you add; drag to reorder them, swipe left or right to switch: the characters follow your finger and react to the wind
- Fun facts: tap the character three times and it tells you one of 100 facts about umbrellas
- Hour by hour: swipe up for today's and tomorrow's chart and the best time to go out
- "When I'm out": pick the hours you spend outside and only rain in those hours counts
- Says to take a raincoat when the wind is too strong for an umbrella, and warns about strong UV on dry days
- Share the forecast as a picture, in your language or in English
- Asks in the evening whether it was right and keeps the score on your phone
- Report a problem from inside the app; you see everything that goes with the message before you send it
- A daily notification (07:00 by default) when you need an umbrella, plus alerts when the forecast suddenly turns to rain
- Notifications show the characters, with buttons and a countdown to the rain; or switch to simple ones
- Tap the weather to see how strong it is, and turn on advice on what to wear
- Optional: a reminder the evening before, and one not to leave your umbrella behind once the rain is over
- Checks GitHub for a new version when you open it and every 15 minutes while it is open, and downloads and installs new versions from inside the app
- 14 languages; follows the language of your phone, with English as the fallback
- Four animated backgrounds that follow the weather, four gradient themes (Sunset by default) and three icon styles, the same everywhere or different for each place
- A resizable home screen widget for one or two places, refreshed about once an hour
- Six app icons and six fonts to choose from

See [what's new](CHANGELOG.md).

## Testers

- **Әсемхан**: Kazakh, credited for the text bug fix in 2.2
- **Proxima**: Italian, no bugs found

## Build

On Ubuntu:

```
sudo apt install default-jdk aapt dalvik-exchange zipalign apksigner curl unzip
KEY_PASS=your-password ./build.sh
```

This runs the tests and writes `UmmBrella-<version>.apk`. The signing key `kljuc.jks` is not in the
repository. If it is missing, the script creates a new one, and an APK signed with a different key
cannot be installed over an existing copy of the app.

The fonts in `assets/fonts` (Nunito, Montserrat, Literata, Caveat, Pixelify Sans) are reduced versions of the originals, under the SIL Open Font License; the license texts are next to them.
