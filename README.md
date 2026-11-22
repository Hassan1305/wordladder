# WordLadder

**Help in the moment. Practice that remembers.**

WordLadder helps people with aphasia find words. When a word won't come, point the camera at the object. Instead of being told the word, you get a ladder of hints, one per tap: what it's used for, what kind of thing it is, the first sound, and only then the word. Each step gives a chance to find the word yourself. In the evening, the day's stuck words become a personal practice deck.

> WordLadder is a communication practice aid. It supports speech therapy and does not replace it. It does not diagnose or treat any condition.

Built for Google #BuildHybridAI 2026 with **Firebase AI Logic** hybrid inference.

## How AI is used (hybrid routing)

| Feature | Where it runs | Inference mode | Why |
|---|---|---|---|
| Identify object from webcam photo | On-device (Gemini Nano in Chrome) | `ONLY_ON_DEVICE`, or `PREFER_ON_DEVICE` if the user opts in to cloud | Fast, works offline, the photo stays on the device |
| Cue ladder (text) | On-device first | `PREFER_ON_DEVICE`, with a built-in template if that fails | Short text, needs to work offline |
| "Describe it" tiles → candidate words | On-device first | `PREFER_ON_DEVICE` | Offline fallback when there's no photo |
| "Ask the cloud" for a photo | Cloud | `ONLY_IN_CLOUD`, asked per photo | Only with explicit consent |
| Practice deck ladder | Cloud first | `PREFER_IN_CLOUD` | Not urgent, so we use the higher-quality model |
| Practice deck illustration (Nano Banana) | Cloud | cloud model | Image generation isn't available on-device. It is drawn from a **text description**, never from the photo |
| Practice deck audio (Gemini TTS) | Cloud | cloud model | Natural voice, saved with the deck |
| Picture library (77 everyday words + 10 tiles) | Cloud, generated once | Nano Banana | Bundled as static files, so cards and picture choices work offline and without image quota |
| Word voice clips (77 words) | Cloud, generated once | Gemini TTS | The revealed word is spoken in a natural voice even offline |

Code: [`web/src/ai/hybrid.ts`](web/src/ai/hybrid.ts) (hybrid models), [`web/src/ai/cloudMedia.ts`](web/src/ai/cloudMedia.ts) (image and TTS). The app shows a small badge saying whether each result was produced on-device or in the cloud. It uses `response.inferenceSource` and can be switched off in Settings.

## Firebase products

- **AI Logic**: all inference, using the Gemini Developer API backend.
- **App Check**: reCAPTCHA Enterprise. Debug tokens are used for judging.
- **Auth**: anonymous sign-in. Family members join with an invite code.
- **Firestore**: circles, stuck moments (text only), per-word progress, decks, and wins.
- **Storage**: generated deck images and audio only.
- **Remote Config**: model IDs, confidence threshold, deck size, and feature flags.
- **Hosting**: the web app.

## Privacy

- Photos are processed in memory and are never saved or uploaded. The only exception is when the user taps "Ask the cloud", which clearly says the photo will be sent.
- The cloud receives only text: the word, its category, and a short visual description.
- The app uses pseudonyms only ("Dad", "Sam"). The repo and the demo contain no real personal data.

## Run locally

Requirements: Node 20+. For on-device AI you also need desktop Chrome 139+ on hardware that supports the Prompt API.

1. Create a Firebase project. Enable **AI Logic** (Gemini Developer API), **Authentication** (Anonymous), **Firestore**, **Storage**, and **App Check** (reCAPTCHA Enterprise).
2. Add a web app, then:
   ```bash
   cp web/.env.example web/.env.local   # fill in the config values
   ```
3. Install and start:
   ```bash
   cd web && npm install && npm run dev
   ```
4. Open the console and copy the App Check debug token. Add it in Firebase console → App Check → Manage debug tokens.
5. Deploy the rules and hosting (Firebase CLI):
   ```bash
   npx firebase-tools deploy --only firestore:rules,storage,hosting
   ```

## Picture library

[`web/public/library`](web/public/library) holds a picture and a short voice clip for 77 everyday words (kettle, glasses, keys…), plus pictures for the "Describe it" tiles. They were generated once with Nano Banana and Gemini TTS through Firebase AI Logic, using the same code paths as the app ([`web/src/dev/LibraryPage.tsx`](web/src/dev/LibraryPage.tsx)).

- Practice cards use a library picture when one exists and only call Nano Banana for other words.
- "Is it one of these?" choices show the picture next to each word.
- When a word is revealed, its voice clip plays, falling back to the device voice.

To add words, edit [`web/src/library/words.ts`](web/src/library/words.ts), run `npm run dev`, open `http://localhost:5180/?library`, and click the buttons. Existing files are skipped.

## Demo account for judges

On first launch, tap **👀 Explore a demo account**. It opens a made-up user ("Dad") with two weeks of history:

- 30 stuck moments across 12 everyday words (kettle, remote, glasses, keys…)
- 8 "words found again" wins on the family wall, some with hearts from family
- a 6-card practice deck generated in the cloud, with a Nano Banana illustration drawn from a short text description and Gemini TTS audio

Everything in the demo is fictional. You can also use the camera, Describe it, and the hint ladder from the demo account. To start your own account instead, choose "I want help finding words".

### Re-creating the demo data

The seeder is in [`web/src/dev/seed.ts`](web/src/dev/seed.ts). It is only included in dev builds.

1. Run `npm run dev` in `web/`, then open `http://localhost:5180/?seed`.
2. Click **Create demo account**. It signs in as a new anonymous user, writes the history, and builds the deck in the cloud. The deck needs image-generation quota.
3. Put the invite code it prints into `web/.env.local` as `VITE_DEMO_INVITE_CODE=...` and rebuild.

The deck's images and audio are stored in Firestore, so the demo keeps working without generating anything again.

## License

Apache 2.0. See [LICENSE](LICENSE).
