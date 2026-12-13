# WatchPilot: Google Ads App campaign kit (v5.5.1)

App: **WatchPilot: Movie & TV Tracker**, `com.dpjha.moviebuddy`, Android.
This kit replaces the older v5.1 kit in `public/campaign/` (its copy claims CSV import, which is switched off, and its images use AI-generated posters with garbled text).

All visuals are original motion graphics (no real posters, screenshots or streaming-app logos) and the music is original, so there are no image or music rights issues.

---

## 1. Campaign settings

| Setting | Value |
|---|---|
| Campaign type | **App promotion**, then **App campaign**, then **App installs** |
| Platform / app | Android, search `com.dpjha.moviebuddy` |
| Campaign name | `WatchPilot – Installs – India` |
| Location | **India** (the app's lists, languages and where-to-watch data are strongest there). Add other countries later as separate campaigns. |
| Languages | English, Hindi, Tamil, Telugu, Malayalam, Kannada, Bengali, Marathi |
| Bidding | Focus on **Installs**. Leave **target cost per install empty for the first 7–10 days** so Google can learn, then set it near the real average you see. |
| Daily budget | Start with **₹500–1,000 per day**. Google suggests a budget of about 50× your target cost per install once you set one. |
| Start date | Today. Don't set an end date: pause it manually. |

**Phase 2 (after about 2–3 weeks):** once installs are steady, create a second campaign that optimizes for **In-app actions** using the conversions below.

### Conversions
- `first_open` (installs) is tracked automatically once the app is linked from Google Play in Google Ads (**Tools**, then **Linked accounts**, then **Google Play**).
- Link **Firebase** in Google Ads, then import these events, which the app logs:
  - `watchlist_added`: an engaged user. Use it as the in-app action in phase 2.
  - `pro_plan_unlocked`: a Pro purchase. Use it for value once you have 10 or more a week.
  - `paywall_viewed`: an observation-only signal.
- The app's Firebase analytics may depend on the user's consent, so Google Ads can show fewer events than really happen. Play Console's install numbers are the source of truth.

---

## 2. Text assets (all within limits, all true for the current app)

### Headlines (max 30 characters, add all 5)
| # | Headline | Chars |
|---|---|---|
| 1 | What to watch tonight? Sorted | 29 |
| 2 | 3 picks on the apps you have | 28 |
| 3 | Find which app has any movie | 28 |
| 4 | Track every episode, one tap | 28 |
| 5 | Agree on a movie with friends | 29 |

### Descriptions (max 90 characters, add all 5)
| # | Description | Chars |
|---|---|---|
| 1 | Pick a mood and how long you have, and get 3 picks on the apps you already use. | 79 |
| 2 | See which of your apps has a movie or show in India. Info only: we don't stream. | 80 |
| 3 | Track episodes with one tap and see your next episode in a home-screen widget. | 78 |
| 4 | Lists in up to 4 languages: Hindi, Tamil, Telugu, Malayalam, Kannada and more. | 78 |
| 5 | Swipe Match with friends to agree on a movie. Pro adds Money saver and no ads. | 78 |

---

## 3. Images (15, `images/`)
Five concepts, each in Google's three App campaign ratios. Upload all 15. Each is under 300 KB (the limit is 5 MB).

| Concept | 1.91:1 (1200×628) | 1:1 (1200×1200) | 4:5 (1200×1500) |
|---|---|---|---|
| Still nothing to watch? | `gads_tonight_landscape_1200x628.jpg` | `gads_tonight_square_1200x1200.jpg` | `gads_tonight_portrait_1200x1500.jpg` |
| 3 picks. Done. | `gads_picks_landscape_1200x628.jpg` | `gads_picks_square_1200x1200.jpg` | `gads_picks_portrait_1200x1500.jpg` |
| Know where it streams | `gads_where_landscape_1200x628.jpg` | `gads_where_square_1200x1200.jpg` | `gads_where_portrait_1200x1500.jpg` |
| Track every episode | `gads_track_landscape_1200x628.jpg` | `gads_track_square_1200x1200.jpg` | `gads_track_portrait_1200x1500.jpg` |
| Watch in your language | `gads_language_landscape_1200x628.jpg` | `gads_language_square_1200x1200.jpg` | `gads_language_portrait_1200x1500.jpg` |

`images_overview.jpg` shows all 15 together.

## 4. Videos (3, `videos/`)
These are the same 27-second spot as the Instagram reel, with original music and scene cuts on the beat, in all three orientations. The end card says "For Android phones & tablets" instead of "Link in bio".

| File | Ratio | Size | Used for |
|---|---|---|---|
| `gads_video_landscape_16x9_1920x1080.mp4` | 16:9 | 32.6 MB | YouTube in-stream, Display |
| `gads_video_square_1x1_1080x1080.mp4` | 1:1 | 23.1 MB | Discover, Display, feeds |
| `gads_video_vertical_9x16_1080x1920.mp4` | 9:16 | 19.0 MB | YouTube Shorts, AdMob full-screen |

**Google Ads takes videos only as YouTube links.** Upload all three to your YouTube channel as **Unlisted** (they stay off your channel page but ads can use them). Use these titles:
- `WatchPilot – What to watch tonight (16:9)`
- `WatchPilot – What to watch tonight (1:1)`
- `WatchPilot – What to watch tonight (Shorts)`

---

## 5. Launch steps
1. **YouTube:** upload the 3 videos as Unlisted and copy their links.
2. **Google Ads:** go to ads.google.com, click **+ New campaign**, then **App promotion**, then **App campaign**, then **App installs**, choose Android and find `com.dpjha.moviebuddy`.
3. **Settings:** location, languages, bidding and budget as in section 1.
4. **Ad group:**
   - Paste the 5 headlines and 5 descriptions.
   - Upload the 15 images.
   - Add the 3 YouTube links.
   - Skip HTML5.
5. **Billing:** add the payment method yourself in Google Ads billing.
6. **Publish.** Ads go through policy review, usually within a day.
7. **Week 1:** don't change anything for 7 days, because changes restart Google's learning. Then:
   - Check **Assets**. Each asset gets a Low, Good or Best rating; replace the Low ones.
   - Compare cost per install with Play Console's **Acquisition reports** (source: Google Ads).
   - Set a target cost per install close to what you're paying.

## 6. Claims check
- "3 picks on the apps you have" / "streaming on your apps": the Tonight picker only picks titles checked to be on your chosen apps in your country. It needs a free sign-in.
- "Stream, rent or buy … in your country": where-to-watch shows these provider types for your region (data from JustWatch).
- "Track every episode, one tap", "home-screen widget": +1 Ep and the Continue-watching widget exist in the app.
- "Up to 4 languages: Hindi, Tamil, Telugu…": this matches the language picker.
- "Swipe Match": joining a room is free; hosting without limits is Pro. The copy doesn't claim unlimited for free.
- "Pro adds Money saver and no ads": true, and Pro is labelled as Pro.
- "Get it free on Google Play": the app is free, and Pro is optional.
- Not claimed: CSV import (switched off), streaming inside the app (it doesn't stream), use without an account (guests can only browse).

## Launched (8 Dec 2026)

- Campaign: "WatchPilot | Android | India | Installs" (Google Ads campaign ID 24606837096), status Eligible (Learning)
- App installs, Android; India (presence); languages EN, HI, TA, TE, ML, KN, BN, MR
- Bidding: install volume, all users, no target CPI; budget ₹100/day
- Ad group 1: 5 headlines, 5 descriptions, 15 images, 3 videos (ad strength: Average)
- YouTube videos (Unlisted): https://youtu.be/7qP_qnQ_HNE (16:9), https://www.youtube.com/shorts/SkrZ8zECP64 (1:1), https://www.youtube.com/shorts/4eqkwWVaamc (9:16)
- Next: after ~2–4 weeks with in-app purchase conversions tracked, move to in-app actions, then tROAS

### Review fixes (8 Dec 2026)

- Paused the campaign for review before it served any ads (₹0 spent).
- Google disapproved the headline "Hindi, Tamil, Telugu & more" for **Copyrighted content** (certificate required). It probably read as offering regional films. Replaced it with "Agree on a movie with friends" (Swipe Match). The other 27 assets passed review.
- Display ads also use the Play listing's feature graphic. The current one shows AI-made poster art with garbled titles and an "Install free today" button. New replacement: `play_feature_graphic_1024x500.png` (abstract tiles only, no call-to-action or price text). Upload it in Play Console → Store presence → Main store listing → Feature graphic.

### 9 Dec 2026: copyright resubmit
- Whole ad disapproved: "Copyrighted content (Global Certificate Missing)". Appeal filed by owner.
- Play listing phone screenshots replaced with blurred-artwork versions (`../screenshots-5.5-noart/`), published 9 Dec.
- Headline 3 and descriptions 1–2 reworded to drop "stream/streaming" (so the app doesn't read as a streaming service), then saved, which resubmitted the ad and its destination for review.
- Same day: 10-inch tablet screenshots replaced with blurred-artwork versions (`../screenshots-5.5-tablet-noart/`) and sent for Play review.
- 11:21: ad re-disapproved automatically after the resubmit; first appeal closed.
- Play short description changed to "Movie & TV tracker and watchlist. Shows where to watch; we don't stream." (72). Full description: added a 2nd paragraph "WatchPilot does not stream, host or download any movies or TV shows…", "official trailers from YouTube", and "All titles, posters and trademarks belong to their respective owners." Other lines unchanged. Sent for Play review.
- Second appeal submitted by owner: "Made changes to comply with policy", all ads in the campaign.
- ASO pass (same day): short description "Watchlist, episode tracker & where to watch. Picks for tonight. No streaming." (77). Phone + 10-inch tablet screenshots replaced with captioned versions (`../screenshots-5.5-captioned/`). Sent for Play review. Once the appeal is approved, consider swapping "No streaming." for "Hindi & regional lists."
- 11 Dec 2026: campaign Eligible (Learning) after support case. Freeze ad text, assets and Play listing until learning ends; then revisit the 'No streaming.' short-description swap and extra headlines.
