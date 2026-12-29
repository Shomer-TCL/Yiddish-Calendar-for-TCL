# Shomer Calendar (Yiddish Calendar)

The calendar app of the Shomer ROM for the TCL Flip 2 (4058G, Android 11): a Hebrew calendar for Yiddish-speaking users, made for keypad flip phones. It is a modified version of [Yiddish Calendar for TCL](https://github.com/UsherK62/Yiddish-Calendar-for-TCL-) by Yidtech-101. It also works by touch. The month grid is [kizitonwose/Calendar](https://github.com/kizitonwose/Calendar). Hebrew dates, the weekly parsha, and holidays come from [KosherJava Zmanim](https://github.com/KosherJava/zmanim).

There are no ads, and the app does not use the internet. Calendar permission is requested only when you choose **Settings → Save events to → Use phone calendar**. Local events and offline calendar lookups need no permission prompt. Location permission is asked only if you pick GPS for zmanim; it uses Android’s location services, not the Google Play Services SDK. The app itself makes no network requests. Android backup is enabled; the operating system may back up preferences and local events according to your phone’s backup settings.

Editable events in the phone calendar can be deleted in the app after confirmation and a fresh match of the selected event and calendar access. Read-only events cannot be deleted. Deletions from synced calendars can also sync to the account.

This is version 0.1.6 (package `com.shomer.calendar`). It runs on Android 5.0 and up, and it targets Android 11.

## Features

- The month grid defaults to right-to-left, with Sunday on the right. Calendar system, language and grid direction are independent choices.
- Hebrew dates use transliterated month names and digits in English and Hebrew letters in Hebrew or Yiddish. Hebrew months are the usual view: a large Hebrew day and a small Gregorian day. Gregorian months put the Gregorian day first. Switch between them with # or with Settings → Hebrew months.
- On Shabbos the screen shows the weekly parsha (שבת פרשת) when Show parsha is on. Saturday is labeled שבת, and an ordinary Friday is called ערב שבת.
- Yom Tov, Chol Hamoed, fasts, Chanukah, Purim, and Rosh Chodesh have a short Hebrew label on the grid, such as פסח, ר״ה, or ר״ח. The label is shrunk or abbreviated so it never overlaps the day number. Open the day to see the full Yom Tov, Rosh Chodesh, or special Shabbos name. Shabbos, Yom Tov, and Rosh Chodesh days are tinted.
- The day screen shows Daf Yomi (Bavli), Dirshu Amud Yomi (including the exact page side), and the Omer count when they apply. The learning schedules come from a compact, validated offline Hebcal dataset; each has its own display switch. [Data provenance and refresh procedure](HEBCAL_LEARNING.md).
- **In Israel** follows the calendar used in Israel. Leave it off for the diaspora calendar.
- **Date at nightfall** is on by default. After 8.5° nightfall, “today” becomes the next Hebrew date. **Nightfall place** uses the saved zmanim place by default (including the last saved GPS fix); you can instead fix it to Brooklyn or Jerusalem. Until a zmanim place is saved, the legacy defaults are Brooklyn for diaspora and Jerusalem for Israel. Selecting a place does not change the Israel/diaspora festival rules. If nightfall cannot be calculated for that date and place, the date changes at midnight in that place's time zone. Turning the feature off uses the phone's midnight.
- Light and dark themes. The calendar follows the phone's setting unless one is picked in Settings.
- Days with an event show a dot. Open the day to see the events. A new event can last one day or several (up to 30), and it can repeat every day, every week, every month, or every year. Save it to a calendar on the phone, or keep it on this phone only. Reminders can be requested for phone-calendar events; the app reports a provider reminder failure. Local-only events do not have reminders. Newly saved timed repeats use the time zone where they were created; older local events keep their existing behavior.
- **Zmanim.** When enabled, the day screen can show a Zmanim row among the events, with sunrise and sunset (and candle lighting or havdalah on those days). OK opens the enabled times available for that date. The list can include: dawn (19.8°, 16.1°, 72 min), misheyakir (11.5°, 10.2°), sunrise, latest Shma and Tefila (MGA 19.8°, 16.1°, 72 min; GRA), midday, mincha gedola and ketana, plag (GRA, MGA 72), sunset, bein hashmashos (13.24°, 58.5 min), nightfall (7.083°, 8.5°, 42, 50, 72 min), midnight, civil dawn and dusk; plus candle lighting, Shabbos/Yom Tov ends, fast begins/ends and the chametz times on their days. All from KosherJava. Left/Right change the day, 0 goes to today, OK on a time shows its opinion. Settings → Zmanim: show on day screen, place (built-in city list, typed coordinates with time zone, or GPS), elevation, candle-lighting minutes, havdalah, place details, simple or grouped list, seconds, 24-hour clock, and which times are shown.
- Menu → Help explains the keys. Settings → About, then the left soft key (Keys), opens a key test that shows the code of each key the phone sends.

## Phones and screens

Screens stay in portrait and are laid out for a small keypad phone, about 240×320 dp (a TCL Flip 2). The same screens also fit a taller phone such as the LG Exalt (about 240×400 dp).

Move with the D-pad. The left soft key is the menu: the phone may send it as the left soft key, Menu, or F1, including on TCL phones and some Kyocera and LG phones. The right soft key is Add on the month screen and Back on other screens (right soft key or F2, including TCL and Sonim XP3).

A touchscreen is optional. Tap a day to select it, and tap it again to open it. Long-press a day to add an event for that day. The Gregorian month title always includes the year (the short name, such as "Dec 2026", is used when the full name does not fit). Swipe the month grid up or down: it follows your finger and always settles on one whole month. Taps on days, rows, and the words on the bottom bar show a short ripple. Pop-ups fade in gently. The D-pad highlight slides to the next day on a single press; holding a direction moves without that slide, so the ring does not jump around. Jumping to Today gives that day a short glow; soft-key labels dim briefly when they are pressed or tapped. Tap the words on the bottom bar to use them like the soft keys.

## Keys

On the month screen:

- **OK** or **5** opens the selected day.
- The **D-pad** moves to another day. In the right-to-left grid, the next day is to the left.
- **4** and **6** change the month, in that same direction.
- **1** and **3** change the year.
- **0** jumps to today.
- **\*** goes to a date. Type it as MMDDYYYY.
- **#** switches between Hebrew months and Gregorian months.
- The **left soft key** opens the menu in the bottom-left corner: Today, Go to date, Add event, Settings, Help. Press a number, or move to an item and press OK, or tap it.
- The **right soft key** starts a new event.
- **Back** leaves the screen.

In Settings, **0** switches the language back to English.

On New event, press OK or tap a row to change it. Days sets how long the event lasts. The left soft key saves.

## Languages

The first Settings row selects one complete language: **English**, **עברית**, or **אידיש**. All interface labels, date presentation, learning labels, time names, tips, and Help/About follow that choice. English uses transliterated Jewish calendar names; Hebrew and Yiddish use their own language, with familiar traditional names. The Yiddish Save key deliberately reads “Save.”

Press 0 in Settings to return to English. Old mixed English/Hebrew menus migrate to English; old Yiddish mode migrates to Yiddish. Changing language or calendar type does not change the preferred grid direction. The app keeps existing events, calendar targets and settings.

## ROM requirements

- Install the ordinary `com.shomer.calendar` APK. It needs no platform signing, privileged-app placement, privapp-permissions XML, or Android default-app role. Keep the same release signer for in-place updates.
- Local events and manual locations work offline without Android calendar or location grants. Phone-calendar save/delete and provider reminders require a working Android CalendarProvider, an editable calendar and the applicable read/write grants. Keep provider support even if the stock Calendar UI is not visible. The Calendar app asks only when a calendar integration is used; do not pre-grant those permissions for local-only use.
- The in-app Delete action follows the selected calendar's edit access after confirmation; read-only calendars stay protected. A synced provider can propagate deletes. Local-only events have no reminder service.
- GPS is optional. Preserve normal Android location access only for users who choose it. Bundled cities/manual coordinates work without a location grant or Google Play Services.
- Preserve D-pad/OK and soft keys (including supported Menu or F1/F2 alternatives). Verify actual keypad focus and bottom soft bar on the Flip 2; neither emulator testing nor provider behavior alone proves the stock ROM path.

## Building

Needs JDK 17 and the Android SDK (compileSdk 36).

```
./gradlew :app:assembleRelease   # app/build/outputs/apk/release/app-release-unsigned.apk
./gradlew :app:assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
```

The release build has no signing config; sign the APK with `apksigner` afterwards.
The `:calendarlib` module compiles the vendored kizitonwose Calendar sources from `Calendar/`.

The **Calendar tests** workflow runs unit tests and an Android 11 emulator journey through selected-date navigation, saving one synthetic local event and reopening it after restart. It does not request calendar-provider or location access and does not run on a personal device. Releases remain manual; no APK is uploaded or published by this workflow.

## Credits

- [Yiddish Calendar for TCL](https://github.com/UsherK62/Yiddish-Calendar-for-TCL-), Copyright (C) 2026 Yidtech-101: the original app; modified by Shomer in 2026 (zmanim, package renamed to `com.shomer.calendar`)
- [kizitonwose/Calendar](https://github.com/kizitonwose/Calendar) (MIT), vendored with a small fork in `Calendar/` (see `Calendar/FORK_CHANGES.md`)
- [Hebcal.com](https://www.hebcal.com/home/195/jewish-calendar-rest-api) (CC BY 4.0), compacted schedule metadata; see HEBCAL_LEARNING.md.
- [KosherJava Zmanim](https://github.com/KosherJava/zmanim) (LGPL 2.1), used unmodified as a Gradle dependency for Hebrew dates, parsha, holidays and zmanim
- [Noto Sans Hebrew](https://github.com/notofonts/hebrew) (SIL Open Font License 1.1), bundled in `app/src/main/res/font/`

## License

Copyright (C) 2026 Yidtech-101. Modifications by Shomer, 2026.

This app's own code is GPL-2.0-only with an additional permission to link with Apache-2.0 libraries; the full text and the permission are in `LICENSE`. The bundled and linked third-party works keep their own licenses: kizitonwose/Calendar under MIT in `Calendar/`, KosherJava under the LGPL 2.1 and Noto Sans Hebrew under the OFL, as listed in `THIRD_PARTY_LICENSES.md`, `licenses/` and `NOTICE`.
