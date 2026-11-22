// Dev-only: builds a demo circle with a deck generated LIVE in the cloud
// (Nano Banana + Gemini TTS), to refresh the static demo deck in public/demo.
// Visitors use createDemoAccount() in data/demo.ts instead, which needs no generation.
//
// Run it from the dev server: npm run dev, then open http://localhost:5180/?seed
// It signs in as a fresh anonymous user, so it never touches your own account.
import { signInAnonymously } from 'firebase/auth';
import { auth } from '../firebase';
import { createCircle, getInviteCode, todayKey } from '../data/store';
import { buildDeck } from '../data/deck';
import { DEMO_DECK_WORDS, DEMO_WORDS, writeDemoHistory } from '../data/demo';

export async function seedDemo(log: (msg: string) => void, withDeck = true) {
  log('Signing in as a fresh anonymous demo user…');
  await auth.signOut();
  const { user } = await signInAnonymously(auth);
  const profile = await createCircle(user.uid, 'Dad');
  const cid = profile.circleId;
  log(`Created demo circle ${cid}.`);
  const { moments, wins } = await writeDemoHistory(cid);
  log(`Wrote ${moments} stuck moments, ${DEMO_WORDS.length} words, ${wins} wins.`);

  if (withDeck) {
    log('Building the practice deck in the cloud (images + voice). This takes about a minute…');
    const deckWords = DEMO_DECK_WORDS.map((d) => DEMO_WORDS.find((w) => w.word === d)!);
    const cards = await buildDeck(cid, deckWords, log, todayKey());
    const missing = cards.filter((c) => !c.imageUrl || !c.audioUrl).map((c) => c.word);
    log(
      missing.length
        ? `Deck saved, but these cards are missing an image or audio: ${missing.join(', ')}.`
        : `Deck saved: ${cards.length} cards, all with images and audio.`,
    );
  }

  const inviteCode = await getInviteCode(cid);
  log(`Done. Circle invite code: ${inviteCode}`);
  return { circleId: cid, inviteCode };
}
