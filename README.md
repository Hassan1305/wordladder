# WordLadder

**Help in the moment. Practice that remembers.**

WordLadder helps people with aphasia find words. When a word won't come, point the camera at the object. Instead of being told the word, you get a ladder of hints, one per tap: what it's used for, what kind of thing it is, the first sound, and only then the word. Each step gives a chance to find the word yourself. In the evening, the day's stuck words become a personal practice deck.

> WordLadder is a communication practice aid. It supports speech therapy and does not replace it. It does not diagnose or treat any condition.

Built for Google #BuildHybridAI 2026 with **Firebase AI Logic** hybrid inference.

## How AI is used (hybrid routing)

| Feature | Where it runs | Inference mode | Why |
|---|---|---|---|
| Identify object from a photo | On-device (Gemini Nano on the phone, or in Chrome on the web) | `ONLY_ON_DEVICE`, or `PREFER_ON_DEVICE` if the user opts in to cloud | Fast, works offline, the photo stays on the device |
| Cue ladder (text) | On-device first | `PREFER_ON_DEVICE`, with a built-in template if that fails | Short text, needs to work offline |
| "Describe it" (where it is → what kind → tap its picture) | On the device, no AI | Library pictures and hand-written hints | Works with no photo and no connection |
| "Ask the cloud" for a photo | Cloud | `ONLY_IN_CLOUD`, for that one photo | Only with explicit consent |
| Practice deck ladder | Cloud first | `PREFER_IN_CLOUD` | Not urgent, so we use the higher-quality model |
| Practice deck illustration (Nano Banana) | Cloud | cloud model | Image generation isn't available on-device. It is drawn from a **text description**, never from the photo |
| Practice deck audio (Gemini TTS) | Cloud | cloud model | Natural voice, saved with the deck |
| Picture library (140 everyday words + 10 tiles) | Cloud, generated once | Nano Banana | Bundled as static files, so cards and picture choices work offline and without image quota |
| Word voice clips (140 words) | Cloud, generated once | Gemini TTS | The revealed word is spoken in a natural voice even offline |

Code: [`web/src/ai/hybrid.ts`](web/src/ai/hybrid.ts) (hybrid models), [`web/src/ai/cloudMedia.ts`](web/src/ai/cloudMedia.ts) (image and TTS). The app shows a small badge (**On device**, **Cloud** or **Built-in**) saying where each result came from. It uses `response.inferenceSource` and can be switched off in Settings.

## Firebase products

- **AI Logic**: all inference, using the Gemini Developer API backend.
- **App Check**: enabled for AI Logic (basic enforcement). Sideloaded Android builds use the App Check debug provider with a dedicated test token; the web app uses reCAPTCHA Enterprise when a key is configured.
- **Auth**: anonymous sign-in. Family members join with an invite code.
- **Firestore**: circles, stuck moments (text only), per-word progress, decks, wins, and generated deck files. Uses the persistent offline cache, so saving a stuck word works with no connection and syncs later.
- **Remote Config**: model IDs, deck size, and feature flags.
- **Hosting**: configured for the web app, installable as a PWA.
- Cloud Storage is optional (`VITE_DECK_STORAGE=storage`). By default deck files live in Firestore, so the app runs on the free Spark plan.

## Works offline

The app is a PWA. After one visit, the app shell, the picture library and the demo deck are cached by a service worker. With no connection:

- 📷 identify and the hint ladder run on Gemini Nano in Chrome (`ONLY_ON_DEVICE` / `PREFER_ON_DEVICE`)
- stuck words are saved to Firestore's offline cache and sync when the device is back online
- library pictures and voice clips still load

Only the evening deck needs the cloud. The app says so plainly when it is offline.

## Privacy

- Photos stay on the device by default; onboarding asks where photos should go. A photo is sent to Google only if the user allows it: once, with "Ask the cloud" (which says the photo will be sent), or with the "Let the cloud help with photos" setting.
- On Android, your own photo of a word is kept on the phone as your practice picture. It is not uploaded.
- My words photos are stored in your family group's private Firestore space, readable only by its members.
- Practice cards are made from text only (the word, its category and a short description), never from a photo.
- The app uses pseudonyms only ("Dad", "Sam"). The repo and the demo contain no real personal data.

## Run locally

Requirements: Node 20+. For on-device AI you also need desktop Chrome 139+ on hardware that supports the Prompt API.

1. Create a Firebase project. Enable **AI Logic** (Gemini Developer API), **Authentication** (Anonymous), **Firestore**, and **App Check** (reCAPTCHA Enterprise).
2. Add a web app, then:
   ```bash
   cp web/.env.example web/.env.local   # fill in the config values
   ```
3. Install and start:
   ```bash
   cd web && npm install && npm run dev
   ```
4. If you enforce App Check on your own project, copy the App Check debug token from the console output and register it in Firebase console → App Check → Manage debug tokens.
5. Deploy the rules and hosting (Firebase CLI):
   ```bash
   npx firebase-tools deploy --only firestore:rules,hosting
   ```

## Picture library

[`web/public/library`](web/public/library) holds a picture, a short voice clip and hand-written hints for 140 everyday words (kettle, glasses, keys…), plus pictures for the "Describe it" tiles. They were generated once with Nano Banana and Gemini TTS through Firebase AI Logic, using the same code paths as the app ([`web/src/dev/LibraryPage.tsx`](web/src/dev/LibraryPage.tsx)).

- Practice cards use a library picture when one exists and only call Nano Banana for other words.
- "Is it one of these?" choices show the picture next to each word.
- When a word is revealed, its voice clip plays, falling back to the device voice.

To add words, edit [`web/src/library/words.ts`](web/src/library/words.ts), run `npm run dev`, open `http://localhost:5180/?library`, and click the buttons. Existing files are skipped.

## Demo account for judges

On first launch, tap **👀 Explore a demo account**. You get your own private copy of a made-up user ("Dad") with two weeks of history:

- 30 stuck moments across 12 everyday words (kettle, remote, glasses, keys…)
- 8 "words found again" wins on the family wall, some with hearts from family
- last night's 6-card practice deck: Nano Banana illustrations drawn from a short text description, and Gemini TTS audio

Every visitor gets a separate copy, so judges never see each other's activity. Everything works from the demo account: the camera, Describe it, the hint ladder, and making today's practice from the words you got stuck on. To leave, open ⚙️ Settings → **Leave the demo**.

The demo deck's pictures and voice were generated once in the cloud through Firebase AI Logic and ship as static files in [`web/public/demo`](web/public/demo), so creating a demo account needs no generation quota. The history is written by [`web/src/data/demo.ts`](web/src/data/demo.ts).

### Regenerating the demo deck

The dev-only seeder ([`web/src/dev/seed.ts`](web/src/dev/seed.ts)) builds a demo circle with a deck generated live in the cloud. Run `npm run dev` in `web/`, open `http://localhost:5180/?seed`, and click **Create demo account**. It needs image-generation quota.

## License

Apache 2.0. See [LICENSE](LICENSE).

## Android app (`android/`)

Native Kotlin + Jetpack Compose app with the same features and the same Firebase data as the web app.

- **Hybrid AI:** Firebase AI Logic with on-device Gemini Nano (ML Kit Prompt API via AICore) and cloud Gemini fallback. Photos are identified on the phone when the model is available; the app checks once at start-up and goes straight to the cloud (with the person's consent for photos) on phones without it.
- **Shared library:** pictures, Gemini TTS voice clips and the demo deck are read from `web/public` as app assets, so both apps ship the same media.
- **Offline:** Firestore's local cache, the bundled library and the phone's own text-to-speech keep the core flow working without a connection.

Build: copy the Firebase web config values into `android/local.properties` (gitignored):

```
sdk.dir=/path/to/Android/sdk
firebase.apiKey=...
firebase.appId=1:...:android:...
firebase.projectId=...
firebase.senderId=...
firebase.storageBucket=...
appcheck.debugToken=...   # registered in Firebase console > App Check > Manage debug tokens
```

then `cd android && ./gradlew assembleRelease`. The APK is in `app/build/outputs/apk/release/`.

## Try it: Android release build

A ready-to-install release build is in [`releases/`](releases/) (`WordLadder-1.0.0.apk`, SHA-256 in `WordLadder-1.0.0.apk.sha256`).

1. Download the APK to an Android phone (Android 8 or newer).
2. Open it and allow "Install unknown apps" for your browser or file manager when Android asks.
3. Open WordLadder and tap **Try the demo**. The demo account is made up and the copy is yours alone.

Notes for testers:
- The build is signed with the debug key, so Android may show an "unknown app" warning. It is meant for testing, not the Play Store.
- Gemini Nano runs on supported phones only (for example Pixel 9). If your phone supports it, the app offers a one-time model download; otherwise it uses the cloud when you allow it, or you can use Describe it. The badge on each result says where the AI ran: **On device**, **Cloud** or **Built-in**.
- Verify the download: `shasum -a 256 WordLadder-1.0.0.apk` should match the `.sha256` file.
