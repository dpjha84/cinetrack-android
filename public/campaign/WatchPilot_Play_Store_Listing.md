# WatchPilot (v5.5.1 • Build 1018) — Google Play Store Listing Pack

**Package ID:** `com.dpjha.moviebuddy`  
**Version:** `5.5.1` (`versionCode: 1018`)  
**App Category:** Entertainment  
**Pricing Model:** Free with In-App Purchases (`pro_monthly`, `pro_annual`, `pro_lifetime`) & Ads (Ad-Free on Pro)

---

## 1. Play Store Main Listing Copy

### App Name (max 30 characters)
`WatchPilot: Movie & TV Tracker` *(30 / 30, as live)*

### Short Description (max 80 characters)
`Watchlist & episode tracker. Find where to watch and what to watch tonight.` *(75 / 80, unchanged from live)*

### Full Description (max 4000 characters)
```
WatchPilot is a movie and TV show tracker that shows where to watch each title in your country and helps you decide what to watch tonight.

WHAT TO WATCH TONIGHT
• Tonight picker: choose a mood, how long you have and who you are watching with, and get 3 picks that are streaming on your apps in your country. Tap the app to start watching.
• Lists for your country: trending, in cinemas, new episodes and upcoming, plus what is popular on each of your streaming apps
• Choose up to 4 languages, including Hindi, Tamil, Telugu, Malayalam, Kannada, Bengali, Marathi, Punjabi and Gujarati. Lists follow your languages.
• Swipe Match: swipe with a partner or friends to find a movie you all like. Joining a room is free.
• Optional Friday evening reminder to pick something for the weekend

WHERE TO WATCH
• Streaming, rent and buy options for your country
• Open a title in the streaming app from its page, where the app supports it

MOVIE & TV SHOW TRACKER
• Build your watchlist and mark titles as Watching, Completed, On Hold or Dropped
• Episode tracker with season progress and one-tap +1 Ep
• Home-screen widget with the shows you are watching and your next episode
• Rate titles from 1 to 10, write reviews, and save favorite titles and actors
• Title pages with trailers, photos, public reviews, cast and More like this
• Wrapped: share a card of your year in movies and TV

YOUR ACCOUNT
• Sign in with Google to save your library and sync it across your Android devices. Without an account you can browse lists and see where titles stream.
• See your saved library and progress offline
• Light, dark or system theme

WATCHPILOT PRO
• Money saver: compare your paid streaming subscriptions with your watchlist and spot ones you could pause
• "My apps" filter for your Library
• New episode alerts for all your shows (free covers 3), plus new season and streaming arrival alerts
• Unlimited Swipe Match hosting
• Cinema DNA insights, unlimited collections and CSV/JSON export
• No ads

WatchPilot does not stream movies or TV shows. This product uses the TMDB API but is not endorsed or certified by TMDB. Streaming availability data is powered by JustWatch.

Monthly and annual Pro subscriptions renew automatically through Google Play unless cancelled before renewal. A one-time lifetime purchase is also available.
```

### Release Notes / What's New (`v5.5.1` — max 500 characters)
```
Fixes in 5.5.1
• Money saver waits until it has checked where your saved titles stream before suggesting an app to pause
• Plan prices read correctly
• Your country is shown first in Region & language, and its flag appears once on title pages
• Clearer note when titles and descriptions stay in English for your language
• Your watch status no longer covers the streaming app logo on posters
```

### Release Notes / What's New (`v5.5.0`, released — max 500 characters)
```
What's new in 5.5
• Tonight picker: choose a mood and how long you have, get picks checked to be streaming on your apps in your country
• Choose up to 4 languages, now with Tamil, Telugu, Malayalam, Kannada, Bengali, Marathi, Punjabi and Gujarati
• Home-screen widget for the shows you're watching
• Optional Friday evening reminder
• Photos, public reviews and More like this on title pages
• Lists show only real data for your country
```

### Removed from the 5.4.1 listing (no longer true in 5.5)
- "Import your watch history from IMDb, Letterboxd, Trakt, Moviebase or CSV" — CSV import is switched off.
- "…or use it without an account" — guests browse only; saving, Tonight and Swipe Match need sign-in.
- "Get picks based on your taste" — replaced by the Tonight picker line.

---

## 2. Google Play Billing SKUs (must match Play Console IDs)

| SKU ID in code (`MonetizationManager.kt`) | Play Console product type | Offering |
|---|---|---|
| `pro_monthly` | Subscription (monthly base plan) | Flexible Pro access + ad removal |
| `pro_annual` | Subscription (annual base plan) | Best value |
| `pro_lifetime` | One-time in-app product | Lifetime Founders Unlock |

Prices are set in Play Console (live listing shows ₹79–₹699 per item). The app queries `pro_monthly` and `pro_annual` as `SUBS` and `pro_lifetime` as `INAPP`; all three must be Active.

---

## 3. Google Play Data Safety & App Content Checklist

| Section | Declaration summary |
|---|---|
| **App access** | Guests can browse lists and see where titles stream. Saving, the Tonight picker and Swipe Match need Google Sign-In; reviewers can sign in with any Google account. |
| **Ads declaration** | Yes, the app contains ads (AdMob banners, trailer interstitials capped at one per 24 hours, optional rewarded trial ads; removed for Pro). |
| **Data collected** | Name & email (Google Sign-In), app activity (watchlist, ratings, searches, chosen languages, completed dates; analytics if enabled), device/other IDs (AdMob advertising ID, Firebase installation/App Check ID). No new data types in 5.5. |
| **Data security** | Encrypted in transit. Account and cloud data deletion in-app (**Profile → Delete Account**) and via `/account-deletion.html`. |
| **Target audience** | 13+ (not directed at children). |
| **Privacy policy URL** | `/public/privacy.html` on your HTTPS domain. |
| **Account deletion URL** | `/public/account-deletion.html` on your HTTPS domain. |
| **app-ads.txt** | `google.com, pub-9351754143985661, DIRECT, f08c47fec0942fa0` at the root of your developer website. |

---

## 4. Store Screenshots (5.5)

Phone screenshots, 1080×1920 (9:16) JPEG, captured from a 5.5 build on an emulator set to India (Hindi + English, Netflix, Prime Video and JioHotstar), dark theme. Files are in `public/campaign/screenshots-5.5/`, in upload order:

1. `01_tonight_picker.jpg` — Tonight picker with picks on the user's apps
2. `02_home_on_your_apps.jpg` — Home: Tonight card and "On your apps" rows
3. `03_where_to_watch.jpg` — Title page with where to watch in India
4. `04_home_screen_widget.jpg` — Continue-watching widget
5. `05_languages.jpg` — Country and up to 4 languages, Indian languages included
6. `06_library_progress.jpg` — Library with episode progress

Tablet screenshots, 2560×1440 (16:9) JPEG, same setup at tablet size (side navigation layout). Use them for both the 7-inch and 10-inch tablet slots. Files are in `public/campaign/screenshots-5.5-tablet/`, in upload order:

1. `01_tonight_picker.jpg` — Tonight picker
2. `02_home_on_your_apps.jpg` — Home with "On your apps" rows
3. `03_where_to_watch.jpg` — Title page with where to watch in India
4. `04_languages.jpg` — Country and languages
5. `05_library_progress.jpg` — Library with progress

Feature graphic: `public/playstore-feature-graphic-1024x500.png`. App icon: `public/playstore-app-icon-512x512.png`.
