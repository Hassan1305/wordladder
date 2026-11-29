import { itemLadder, loadItems } from './myWords';
// Builds the evening practice deck in the cloud from a list of stuck words.
// Shared by the Practice screen and the demo seed script.
import { buildLadder, InferenceMode } from '../ai/hybrid';
import { generateIllustration, generateSpeech } from '../ai/cloudMedia';
import { shrinkImage } from '../lib/image';
import { libraryEntry, libraryImage } from '../library/words';
import { resolveDeckAsset, saveDeck, saveDeckAsset, todayKey, type DeckCard } from './store';

export interface DeckWord {
  word: string;
  visual?: string | null;
  category?: string | null;
}

export async function buildDeck(
  circleId: string,
  words: DeckWord[],
  onProgress?: (msg: string) => void,
  date = todayKey(),
): Promise<DeckCard[]> {
  const out: DeckCard[] = [];
  // "My words" first: the family's own photo and hints, no AI.
  const mine = new Map((await loadItems(circleId).catch(() => [])).map((i) => [i.name.trim().toLowerCase(), i]));
  for (const w of words) {
    onProgress?.(`Making a card for word ${out.length + 1} of ${words.length}…`);
    const own = mine.get(w.word.trim().toLowerCase());
    if (own) {
      out.push({ word: own.name, ladder: itemLadder(own, circleId), imageUrl: `item:${own.id}` });
      continue;
    }
    // Richer cloud ladder for practice (not time-critical).
    const { data: ladder } = await buildLadder(w.word, InferenceMode.PREFER_IN_CLOUD);
    const card: DeckCard = { word: w.word, ladder };
    // Use the bundled picture library when it has the word (no cloud call, works
    // forever); otherwise draw a new one with Nano Banana from the text description.
    card.imageUrl = libraryImage(w.word);
    if (!card.imageUrl) {
      try {
        const visual = w.visual ?? libraryEntry(w.word)?.visual ?? w.category ?? '';
        const img = await generateIllustration(w.word, visual);
        card.imageUrl = await saveDeckAsset(circleId, date, `${w.word}.jpg`, await shrinkImage(img));
      } catch (e) {
        console.warn('image failed (card will have no picture)', w.word, e);
      }
    }
    // Library words ship with a recorded voice clip too: no cloud call needed.
    const pic = libraryImage(w.word);
    if (pic) card.audioUrl = pic.replace(/\.jpg$/, '.wav');
    else try {
      const audio = await generateSpeech(`${w.word}. ${ladder.sentence}`);
      card.audioUrl = await saveDeckAsset(circleId, date, `${w.word}.wav`, audio);
    } catch (e) {
      console.warn('tts failed', w.word, e);
    }
    out.push(card);
  }
  await saveDeck(circleId, out, date);
  return out;
}

/** Turn saved file references into URLs an <img>/<audio> can use. */
export function resolveCards(circleId: string, cards: DeckCard[]) {
  return Promise.all(
    cards.map(async (c) => ({
      ...c,
      itemId: c.imageUrl?.startsWith('item:') ? c.imageUrl.slice(5) : undefined,
      imageUrl: await resolveDeckAsset(circleId, c.imageUrl),
      audioUrl: await resolveDeckAsset(circleId, c.audioUrl),
    })),
  );
}
