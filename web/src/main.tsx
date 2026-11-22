import { StrictMode, lazy, Suspense } from 'react';
import { createRoot } from 'react-dom/client';
import './index.css';

// Firebase services throw at start-up without config, so show setup help instead.
const configured = Boolean(import.meta.env.VITE_FIREBASE_API_KEY);
const App = lazy(() => import('./App.tsx'));
// Dev-only: /?seed opens the demo-account seeder (never shipped in production builds).
const seeding = import.meta.env.DEV && new URLSearchParams(location.search).has('seed');
const SeedPage = import.meta.env.DEV ? lazy(() => import('./dev/SeedPage.tsx')) : () => null;
// Dev-only: /?library opens the picture-library generator.
const libraryGen = import.meta.env.DEV && new URLSearchParams(location.search).has('library');
const LibraryPage = import.meta.env.DEV ? lazy(() => import('./dev/LibraryPage.tsx')) : () => null;

// Dev-only console hooks for checking models: await __wl.hybrid.buildLadder('kettle', 'only_in_cloud')
if (import.meta.env.DEV && configured) {
  void Promise.all([
    import('./ai/hybrid'),
    import('./ai/cloudMedia'),
    import('./data/store'),
    import('./firebase'),
    import('firebase/firestore'),
  ]).then(([hybrid, media, store, fb, firestore]) => {
    // __wl.offline(true) cuts Firestore's network to test offline saving.
    const offline = (on: boolean) => (on ? firestore.disableNetwork(fb.db) : firestore.enableNetwork(fb.db));
    (globalThis as Record<string, unknown>).__wl = { hybrid, media, store, auth: fb.auth, db: fb.db, offline };
  });
}

function SetupNeeded() {
  return (
    <main className="app">
      <section className="screen">
        <h1>WordLadder</h1>
        <p className="cue">Firebase is not configured yet.</p>
        <p className="muted">
          Copy <code>web/.env.example</code> to <code>web/.env.local</code>, fill in your Firebase web app
          config, then restart <code>npm run dev</code>.
        </p>
      </section>
    </main>
  );
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    {configured ? (
      <Suspense fallback={null}>{seeding ? <SeedPage /> : libraryGen ? <LibraryPage /> : <App />}</Suspense>
    ) : (
      <SetupNeeded />
    )}
  </StrictMode>,
);
