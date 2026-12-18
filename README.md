# About
Bodhi Timer is an elegant, minimalist countdown timer.
It is designed mainly for use as a meditation timer but can easily be used for any similar purpose.
This app is free and developed as [open-source](https://github.com/yuttadhammo/BodhiTimer) software. 
It collects no data and uses the minimal permissions necessary.

**Want to help with translating the app? [It's easy](https://www.transifex.com/bodhi-timer/bodhi-timer-app/)**

# Install
[<img src="https://f-droid.org/badge/get-it-on.png" alt="Get it on F-Droid" height="80">](https://f-droid.org/en/packages/org.yuttadhammo.BodhiTimer/)

# Screenshots

| Timer&nbsp; &nbsp; &nbsp;  | Setting up timer | Customization | Settings |
| :--: | :--: | :--: | :--: |
| ![Timer](/fastlane/metadata/android/en-US/images/phoneScreenshots/1_en-US.png) | ![Setting up timer](/fastlane/metadata/android/en-US/images/phoneScreenshots/2_en-US.png) | ![Customization](/fastlane/metadata/android/en-US/images/phoneScreenshots/3_en-US.png) | ![Settings](/fastlane/metadata/android/en-US/images/phoneScreenshots/4_en-US.png) | 

## How to use

Set the time via the clock icon in the top left.  You may set presets by choosing a time then holding down on one of the three preset buttons.

Pause / resume via the button in the bottom left, and stop the timer via the button in the bottom right.  The top right button is the preference button.

Animation may be toggled between an image and one of four circle animations, chosen from the preferences screen.

Bodhi Timer uses exact alarms so the bell can play with the screen off. Check the **Alarm volume** on your phone and try **Preferences → Test Sound** before your first session. Allow notifications to see the countdown and receive silent timer alerts.

## Build and test

Use JDK 17, Android SDK Platform 37.2 and Build Tools 37.0.0. Set `ANDROID_HOME` or specify `sdk.dir` in `local.properties`.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
# Run with a connected Android 17 emulator or test device
./gradlew connectedDebugAndroidTest
```

The debug application ID ends in `.debug` so that tests can run alongside an installed release. The release task uses the existing `key.properties` file when present and builds an unsigned APK otherwise.

## Features

- minimalist full screen UI, no clutter
- uses scroll and fling gestures to set the time
- set up to three presets on the time chooser

- displays two animation types: fade in static image (defaults to Bodhi leaf) and animated Zen Enso (brush circle)
- option to use custom image for fade in

- option for timer auto-restarting
- option to set multiple consecutive timers via the "adv" button
- speech recognition via long-press on clock button (set multiple timers separated by the word "again")

- includes different meditation timer sounds (Burmese bell, Tibetan bell, Tibetan singing bowls, Zen gong, and bird song)
- option to use any ring tone as timer sound
- option to use custom sound file as timer sound
- other apps can start an alarm using a deep link like `bodhi://timer?times=60,120`

- licensed under the [GPL 3+](https://www.gnu.org/licenses/gpl.html)

## Credits

Some code is based on the free and open source [TeaTimer by Ralph Gootee](https://play.google.com/store/apps/details?id=goo.TeaTimer).

The Enso image was drawn by Ryōnen Gensō (1646-1711).
Next to the Enso she has written:
"When you do understand yourself fully,
there is not one thing."

Singing Bowl Low sound
[Recorded by juskiddink](https://freesound.org/people/juskiddink/sounds/122647/)
Licensed under CC-BY-SA 3.0


<!-- Regenerate: pandoc -f gfm -t html -o fastlane/metadata/android/en-US/full_description.txt README.md -->
