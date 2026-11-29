import { Icon } from '../components/Icon';
import { useEffect, useRef, useState, type KeyboardEvent } from 'react';
import { InferenceMode, SUGGEST_TIMEOUT_MS, suggestItemHints } from '../ai/hybrid';
import { SourceBadge } from '../components/SourceBadge';
import { addItem, deleteItem, hasRoom, hintLeaks, KINDS, photoDataUrl, ROOMS, subscribeItems, updateItem, type MyItem } from '../data/myWords';
import { MAX_HINTS, MAX_HINT_LENGTH } from '../lib/hints';
import { useProfile } from '../profile';

const KIND_LABEL = Object.fromEntries(KINDS);

/**
 * "My words": the family's own photos with names (their kettle, "Sarah"). They appear
 * first in Describe it and become practice cards. Shared with the family circle only.
 */
export function MyWords({ onBack }: { onBack: () => void }) {
  const { profile } = useProfile();
  const [items, setItems] = useState<MyItem[] | null>(null);
  const [editing, setEditing] = useState<MyItem | 'new' | null>(null);

  useEffect(() => {
    if (!profile) return;
    return subscribeItems(profile.circleId, setItems);
  }, [profile]);

  if (!profile) return null;
  if (editing) return <ItemEditor item={editing === 'new' ? undefined : editing} onDone={() => setEditing(null)} />;
  const survivor = profile.role !== 'family';

  return (
    <section className="screen">
      <header className="bar">
        <button className="quiet" onClick={onBack}><Icon name="back" size={22} /> Home</button>
      </header>
      <h1 className="title">My words</h1>
      <p className="muted">
        {survivor
          ? 'Photos of your own people and things, with their names. They show up in Describe it and in practice.'
          : 'Add photos of their people and things, with names. They show up on their phone in Describe it and in practice.'}
      </p>

      {items === null && <p className="cue cue-prompt thinking">Loading…</p>}
      {items?.length === 0 && (
        <p className="cue cue-prompt">No photos yet. Try a family member, a pet, or the kettle in the kitchen.</p>
      )}
      {!!items?.length && (
        <div className="my-grid">
          {items.map((i) => (
            <button key={i.id} className="my-card" onClick={() => setEditing(i)} aria-label={`Edit ${i.name}`}>
              <img src={i.photo} alt="" />
              <strong>{i.name}</strong>
              <small>{KIND_LABEL[i.kind] ?? i.kind}</small>
            </button>
          ))}
        </div>
      )}

      <div className="actions">
        <button className="primary big" onClick={() => setEditing('new')}><Icon name="photos" size={22} /> Add a photo</button>
      </div>
    </section>
  );
}

interface Row {
  id: number;
  text: string;
}

function ItemEditor({ item, onDone }: { item?: MyItem; onDone: () => void }) {
  const { profile } = useProfile();
  const [photo, setPhoto] = useState<string | null>(item?.photo ?? null);
  const [name, setName] = useState(item?.name ?? '');
  const [kind, setKind] = useState<string | null>(item?.kind ?? null);
  const [room, setRoom] = useState(item?.room ?? '');
  const nextId = useRef(0);
  const mk = (text = ''): Row => ({ id: nextId.current++, text });
  const [rows, setRows] = useState<Row[]>(() => {
    const r = (item?.hints ?? []).map((h) => mk(h));
    while (r.length < 2) r.push(mk());
    return r;
  });
  const [busy, setBusy] = useState(false);
  /** null = idle; 'model' = first attempt; 'cloud' = on-device took too long, trying the cloud. */
  const [suggesting, setSuggesting] = useState<null | 'model' | 'cloud'>(null);
  const [confirmRemove, setConfirmRemove] = useState(false);
  const [note, setNote] = useState<{ text: string; source?: string } | null>(null);
  const focusId = useRef<number | null>(null);
  const inputs = useRef(new Map<number, HTMLTextAreaElement>());
  /** After a move, keep focus on the moved row's arrow so keyboard users can keep going. */
  const moveFocus = useRef<{ id: number; dir: -1 | 1 } | null>(null);
  const rowsEl = useRef<HTMLDivElement | null>(null);

  // A new row takes focus and scrolls into view, so the keyboard never hides it.
  useEffect(() => {
    if (focusId.current === null) return;
    const el = inputs.current.get(focusId.current);
    focusId.current = null;
    el?.focus();
    el?.scrollIntoView({ block: 'center', behavior: 'smooth' });
  }, [rows.length]);

  useEffect(() => {
    const m = moveFocus.current;
    if (!m || !rowsEl.current) return;
    moveFocus.current = null;
    const q = (dir: number) =>
      rowsEl.current!.querySelector<HTMLButtonElement>(`[data-row="${m.id}"] [data-move="${dir}"]:not(:disabled)`);
    (q(m.dir) ?? q(-m.dir))?.focus();
  }, [rows]);

  const person = kind === 'person';
  const filled = rows.map((r) => r.text.trim()).filter(Boolean);
  const leaking = new Set(rows.filter((r) => hintLeaks(name, r.text)).map((r) => r.id));
  const ready = !!photo && !!name.trim() && !!kind && leaking.size === 0 && !busy && !suggesting;
  const photoAllowed = !!profile?.prefs.cloudPhotoOptIn;
  const canSuggest = !!name.trim() && !!kind && (!person || (!!photo && photoAllowed));

  const onFile = async (f?: File) => {
    if (!f) return;
    setBusy(true);
    try {
      setPhoto(await photoDataUrl(f));
    } finally {
      setBusy(false);
    }
  };

  const setText = (id: number, text: string) => setRows((r) => r.map((x) => (x.id === id ? { ...x, text } : x)));
  const addRow = () => {
    if (rows.length >= MAX_HINTS) return;
    const row = mk();
    focusId.current = row.id;
    setRows((r) => [...r, row]);
  };
  const removeRow = (id: number) => {
    // Keep keyboard focus nearby: the row above, else the one below.
    const n = rows.findIndex((x) => x.id === id);
    const near = rows[n - 1] ?? rows[n + 1];
    setRows((r) => r.filter((x) => x.id !== id));
    if (near) inputs.current.get(near.id)?.focus();
  };
  const moveRow = (id: number, dir: -1 | 1) =>
    setRows((r) => {
      const n = r.findIndex((x) => x.id === id);
      const to = n + dir;
      if (n < 0 || to < 0 || to >= r.length) return r;
      const next = [...r];
      [next[n], next[to]] = [next[to], next[n]];
      moveFocus.current = { id, dir };
      return next;
    });
  // Enter moves to the next hint (or adds one), so a list can be typed without the mouse.
  const onHintKey = (e: KeyboardEvent<HTMLTextAreaElement>, n: number) => {
    if (e.key !== 'Enter' || e.shiftKey || e.nativeEvent.isComposing) return;
    e.preventDefault();
    const next = rows[n + 1];
    if (next) inputs.current.get(next.id)?.focus();
    else if (rows[n].text.trim()) addRow();
  };

  const suggest = async () => {
    if (!kind || !canSuggest || suggesting) return;
    setSuggesting('model');
    setNote(null);
    try {
      // Things: text only, on-device first. People: the AI needs the photo, so only with the
      // cloud-photo permission, and then only in the cloud.
      const blob = person && photo ? await (await fetch(photo)).blob() : undefined;
      const { data, source } = await suggestItemHints({
        name,
        kind,
        existing: filled,
        photo: blob,
        mode: person ? InferenceMode.ONLY_IN_CLOUD : InferenceMode.PREFER_ON_DEVICE,
        onCloudFallback: () => setSuggesting('cloud'),
      });
      setRows((r) => {
        const next = [...r];
        for (const h of data) {
          const empty = next.find((x) => !x.text.trim());
          if (empty) next[next.indexOf(empty)] = { ...empty, text: h };
          else if (next.length < MAX_HINTS) next.push(mk(h));
        }
        return next;
      });
      setNote({ text: 'Added. Change anything you like before saving.', source });
    } catch (e) {
      console.warn('suggestItemHints', e);
      setNote({ text: 'The AI couldn’t write hints this time. Try again, or write them yourself.' });
    } finally {
      setSuggesting(null);
    }
  };

  const save = () => {
    if (!profile || !photo || !kind) return;
    const v = { name, kind, room, hints: filled, photo };
    const p = item ? updateItem(profile.circleId, item.id, profile, v) : addItem(profile.circleId, profile, v);
    void p.catch((e) => console.warn('save item', e));
    onDone();
  };

  const remove = () => {
    if (!profile || !item) return;
    void deleteItem(profile.circleId, item.id).catch((e) => console.warn('remove item', e));
    onDone();
  };

  return (
    <section className="screen">
      <header className="bar">
        <button className="quiet" onClick={onDone}><Icon name="back" size={22} /> Back</button>
      </header>
      <h1 className="title">{item ? 'Edit' : 'Add a photo'}</h1>

      {photo ? <img className="my-photo" src={photo} alt="The photo" /> : <div className="my-photo empty" aria-hidden><Icon name="photos" size={48} /></div>}
      <div className="row">
        <label className="button">
          <Icon name="camera" /> {photo ? 'Retake' : 'Camera'}
          <input type="file" accept="image/*" capture="environment" hidden onChange={(e) => void onFile(e.target.files?.[0])} />
        </label>
        <label className="button">
          <Icon name="photos" size={22} /> Choose
          <input type="file" accept="image/*" hidden onChange={(e) => void onFile(e.target.files?.[0])} />
        </label>
      </div>

      <label className="field">
        <span>Name</span>
        <input value={name} maxLength={40} placeholder="For example: Sarah, or kettle" onChange={(e) => setName(e.target.value)} />
      </label>

      <fieldset className="chips">
        <legend>What is it?</legend>
        {KINDS.map(([k, label]) => (
          <button key={k} className={k === kind ? 'chip on' : 'chip'} aria-pressed={k === kind} onClick={() => setKind(k)}>
            {label}
          </button>
        ))}
      </fieldset>

      {kind && hasRoom(kind) && (
        <fieldset className="chips">
          <legend>Where is it? (optional)</legend>
          {ROOMS.map((r) => (
            <button key={r} className={r === room ? 'chip on' : 'chip'} aria-pressed={r === room} onClick={() => setRoom(r === room ? '' : r)}>
              {r[0].toUpperCase() + r.slice(1)}
            </button>
          ))}
        </fieldset>
      )}

      <fieldset className="hint-list">
        <legend>Hints (optional)</legend>
        <p className="muted">
          Leave the name out. The app adds the first sound itself, and shows two hints at a time, a different pair each time.
        </p>
        <div className="hint-rows" ref={rowsEl}>
          {rows.map((r, n) => {
            const leaks = leaking.has(r.id);
            const warnId = `hint-warn-${r.id}`;
            return (
              <div key={r.id} className="hint-row" data-row={r.id}>
                <div className="hint-input">
                  <textarea
                    ref={(el) => {
                      if (el) inputs.current.set(r.id, el);
                      else inputs.current.delete(r.id);
                    }}
                    rows={1}
                    value={r.text}
                    maxLength={MAX_HINT_LENGTH}
                    aria-label={`Hint ${n + 1}`}
                    aria-invalid={leaks}
                    aria-describedby={leaks ? warnId : undefined}
                    enterKeyHint={n === rows.length - 1 ? 'done' : 'next'}
                    placeholder={n === 0 ? (person ? 'For example: She is your wife.' : 'For example: You boil water in it.') : 'Another way to describe it'}
                    onChange={(e) => setText(r.id, e.target.value.replace(/\s*\n\s*/g, ' '))}
                    onKeyDown={(e) => onHintKey(e, n)}
                    onFocus={(e) => e.currentTarget.scrollIntoView({ block: 'nearest' })}
                  />
                  {leaks && <small id={warnId} className="warn" role="alert">This gives the name away. Describe it without saying “{name.trim()}”.</small>}
                </div>
                {rows.length > 1 && (
                  <div className="hint-move">
                    <button className="round-x" data-move={-1} aria-label={`Move hint ${n + 1} up`} disabled={n === 0} onClick={() => moveRow(r.id, -1)}>
                      <Icon name="up" size={24} />
                    </button>
                    <button className="round-x" data-move={1} aria-label={`Move hint ${n + 1} down`} disabled={n === rows.length - 1} onClick={() => moveRow(r.id, 1)}>
                      <Icon name="down" size={24} />
                    </button>
                  </div>
                )}
                <button className="round-x" aria-label={`Remove hint ${n + 1}`} onClick={() => removeRow(r.id)}>
                  <Icon name="close" size={22} />
                </button>
              </div>
            );
          })}
        </div>
        <div className="row hint-tools">
          <button onClick={addRow} disabled={rows.length >= MAX_HINTS}>
            <Icon name="plus" size={22} /> Add a hint
          </button>
          <button onClick={() => void suggest()} disabled={!canSuggest || !!suggesting} aria-busy={!!suggesting}>
            <Icon name="sparkle" size={22} />{' '}
            {suggesting === 'cloud' ? 'Trying the cloud…' : suggesting ? 'Thinking…' : filled.length ? 'Suggest 3 more' : 'Suggest hints'}
          </button>
        </div>
        {suggesting && (
          <p className="muted thinking" role="status">
            {suggesting === 'cloud'
              ? 'This device was slow, so the cloud model is writing them.'
              : `This can take up to ${Math.round(SUGGEST_TIMEOUT_MS / 1000)} seconds.`}
          </p>
        )}
        {person && !photoAllowed && (
          <p className="muted">Suggestions for people need the photo, so they are off. You can allow it in Settings.</p>
        )}
        {note && (
          <p className="muted" role="status">
            {note.text} <SourceBadge source={note.source} />
          </p>
        )}
      </fieldset>

      <p className="muted"><Icon name="lock" size={16} /> This photo and name are shared with your family group on WordLadder, and no one else.</p>

      <div className="actions">
        <button className="primary big" disabled={!ready} onClick={save}><Icon name="check" size={22} /> Save</button>
        {item && !confirmRemove && (
          <button className="quiet" onClick={() => setConfirmRemove(true)}><Icon name="trash" size={20} /> Remove from My words</button>
        )}
        {item && confirmRemove && (
          <div className="confirm" role="group" aria-labelledby="confirm-remove">
            <p id="confirm-remove" className="muted">Remove “{item.name}”? It goes for everyone in the family group.</p>
            <div className="row">
              <button autoFocus onClick={() => setConfirmRemove(false)}>Keep it</button>
              <button className="primary" onClick={remove}><Icon name="trash" size={20} /> Remove</button>
            </div>
          </div>
        )}
      </div>
    </section>
  );
}
