// Firebase bootstrap: App Check -> Auth -> Firestore/Remote Config -> AI Logic.
// App Check must be initialised before any other Firebase service makes a request.
import { initializeApp } from 'firebase/app';
import { CustomProvider, initializeAppCheck, ReCaptchaEnterpriseProvider } from 'firebase/app-check';
import { getAuth, signInAnonymously, signOut, type User } from 'firebase/auth';
import { initializeFirestore, persistentLocalCache, persistentMultipleTabManager } from 'firebase/firestore';
import { fetchAndActivate, getRemoteConfig, getValue } from 'firebase/remote-config';
import { getAI, GoogleAIBackend } from 'firebase/ai';

declare global {
  // eslint-disable-next-line no-var
  var FIREBASE_APPCHECK_DEBUG_TOKEN: boolean | string | undefined;
}

const env = import.meta.env;

export const app = initializeApp({
  apiKey: env.VITE_FIREBASE_API_KEY,
  authDomain: env.VITE_FIREBASE_AUTH_DOMAIN,
  projectId: env.VITE_FIREBASE_PROJECT_ID,
  storageBucket: env.VITE_FIREBASE_STORAGE_BUCKET,
  messagingSenderId: env.VITE_FIREBASE_MESSAGING_SENDER_ID,
  appId: env.VITE_FIREBASE_APP_ID,
});

// Debug token: in dev (or when VITE_APPCHECK_DEBUG is set) the SDK prints a token to the
// console; register it in Firebase console > App Check > Manage debug tokens.
if (env.DEV || env.VITE_APPCHECK_DEBUG) {
  globalThis.FIREBASE_APPCHECK_DEBUG_TOKEN = env.VITE_APPCHECK_DEBUG_TOKEN || true;
}
// With a debug token set, the SDK skips the provider. Without a reCAPTCHA key
// (dev/judging builds), use a provider that never loads reCAPTCHA.
const appCheckProvider = () =>
  env.VITE_RECAPTCHA_ENTERPRISE_KEY
    ? new ReCaptchaEnterpriseProvider(env.VITE_RECAPTCHA_ENTERPRISE_KEY)
    : new CustomProvider({
        getToken: () => Promise.reject(new Error('No App Check provider configured; use a debug token')),
      });
initializeAppCheck(app, { provider: appCheckProvider(), isTokenAutoRefreshEnabled: true });

// Optional second Firebase project used only for billed cloud generation
// (Nano Banana images, Gemini TTS), e.g. a contest quota project. Generated
// files are saved in the main project, so they keep working after it expires.
const mediaConfig = env.VITE_MEDIA_FIREBASE_API_KEY
  ? {
      apiKey: env.VITE_MEDIA_FIREBASE_API_KEY,
      authDomain: env.VITE_MEDIA_FIREBASE_AUTH_DOMAIN,
      projectId: env.VITE_MEDIA_FIREBASE_PROJECT_ID,
      appId: env.VITE_MEDIA_FIREBASE_APP_ID,
    }
  : null;
const mediaApp = mediaConfig ? initializeApp(mediaConfig, 'media') : app;
if (mediaConfig) initializeAppCheck(mediaApp, { provider: appCheckProvider(), isTokenAutoRefreshEnabled: true });

export const auth = getAuth(app);
// Persistent cache: the profile and word history load with no connection, and
// writes made offline (stuck moments) queue and sync when the device is back online.
export const db = initializeFirestore(app, {
  localCache: persistentLocalCache({ tabManager: persistentMultipleTabManager() }),
});

// All inference goes through Firebase AI Logic (Gemini Developer API backend).
export const ai = getAI(app, { backend: new GoogleAIBackend() });
/** AI Logic instance for image and speech generation (main project unless a media project is set). */
export const mediaAi = getAI(mediaApp, { backend: new GoogleAIBackend() });

// ---- Remote Config -------------------------------------------------------
export const remoteConfig = getRemoteConfig(app);
remoteConfig.settings.minimumFetchIntervalMillis = env.DEV ? 60_000 : 3_600_000;
remoteConfig.defaultConfig = {
  // Defaults; the live values can be changed in Remote Config without a release.
  cloud_text_model: 'gemini-3.5-flash-lite',
  image_model: 'gemini-3.1-flash-image-preview',
  tts_model: 'gemini-3.1-flash-tts-preview',
  tts_voice: 'Kore',
  confidence_threshold: 0.6,
  cue_order: '["use","category","firstSound"]',
  max_deck_size: 8,
  cloud_photo_fallback: true,
  // The device's own speech voice, for instant offline playback of hints.
  use_os_tts: true,
};

export const rc = {
  str: (k: string) => getValue(remoteConfig, k).asString(),
  num: (k: string) => getValue(remoteConfig, k).asNumber(),
  bool: (k: string) => getValue(remoteConfig, k).asBoolean(),
};

export async function initRemoteConfig() {
  try {
    await fetchAndActivate(remoteConfig);
  } catch (e) {
    console.warn('Remote Config fetch failed, using defaults', e);
  }
}

// One shared sign-in: React StrictMode (and fast re-renders) can call this twice,
// and two concurrent anonymous sign-ins would create two different users.
let signInPromise: Promise<User> | null = null;
export function ensureSignedIn(): Promise<User> {
  signInPromise ??= (async () => {
    await auth.authStateReady();
    return auth.currentUser ?? (await signInAnonymously(auth)).user;
  })().catch((e) => {
    signInPromise = null;
    throw e;
  });
  return signInPromise;
}

/** Sign out and start fresh with a new anonymous user (Settings > Start over). */
export async function startOver() {
  await signOut(auth);
  signInPromise = null;
  location.reload();
}
