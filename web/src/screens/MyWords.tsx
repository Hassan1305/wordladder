import { Icon } from '../components/Icon';
import { useEffect, useState } from 'react';
import { addItem, deleteItem, hasRoom, hintLeaks, KINDS, photoDataUrl, ROOMS, subscribeItems, type MyItem } from '../data/myWords';
import { useProfile } from '../profile';

const KIND_LABEL = Object.fromEntries(KINDS);

/**
 * "My words": the family's own photos with names (their kettle, "Sarah"). They appear
 * first in Describe it and become practice cards. Shared with the family circle only.
 */
export function MyWords({ onBack }: { onBack: () => void }) {
  const { profile } = useProfile();
  const [items, setItems] = useState<MyItem[] | null>(null);
  const [adding, setAdding] = useState(false);

  useEffect(() => {
    if (!profile) return;
    return subscribeItems(profile.circleId, setItems);
  }, [profile]);

  if (!profile) return null;
  if (adding) return <AddItem onDone={() => setAdding(false)} />;
  const survivor = profile.role !== 'family';

  const remove = (i: MyItem) => {
    if (confirm(`Remove “${i.name}” from My words? It goes for everyone in the family group.`)) {
      void deleteItem(profile.circleId, i.id);
    }
  };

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
            <button key={i.id} className="my-card" onClick={() => remove(i)} title="Tap to remove">
              <img src={i.photo} alt="" />
              <strong>{i.name}</strong>
              <small>{KIND_LABEL[i.kind] ?? i.kind}</small>
            </button>
          ))}
        </div>
      )}

      <div className="actions">
        <button className="primary big" onClick={() => setAdding(true)}><Icon name="photos" size={22} /> Add a photo</button>
      </div>
    </section>
  );
}

function AddItem({ onDone }: { onDone: () => void }) {
  const { profile } = useProfile();
  const [photo, setPhoto] = useState<string | null>(null);
  const [name, setName] = useState('');
  const [kind, setKind] = useState<string | null>(null);
  const [room, setRoom] = useState('');
  const [hint, setHint] = useState('');
  const [busy, setBusy] = useState(false);

  const leaks = hintLeaks(name, hint);
  const ready = !!photo && !!name.trim() && !!kind && !leaks && !busy;

  const onFile = async (f?: File) => {
    if (!f) return;
    setBusy(true);
    try {
      setPhoto(await photoDataUrl(f));
    } finally {
      setBusy(false);
    }
  };

  const save = () => {
    if (!profile || !photo || !kind) return;
    void addItem(profile.circleId, profile, { name, kind, room, hint, photo }).catch((e) => console.warn('addItem', e));
    onDone();
  };

  return (
    <section className="screen">
      <header className="bar">
        <button className="quiet" onClick={onDone}><Icon name="back" size={22} /> Back</button>
      </header>
      <h1 className="title">Add a photo</h1>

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

      <label className="field">
        <span>First hint (optional)</span>
        <input
          value={hint}
          maxLength={120}
          aria-invalid={leaks}
          placeholder={kind === 'person' ? 'For example: She is your wife.' : 'For example: You boil water in it.'}
          onChange={(e) => setHint(e.target.value)}
        />
        <small className={leaks ? 'warn' : 'muted'}>
          {leaks
            ? `This gives the name away. Describe it without saying “${name.trim()}”.`
            : 'Leave the name out. The app adds the first sound itself.'}
        </small>
      </label>

      <p className="muted"><Icon name="lock" size={16} /> This photo and name are shared with your family group on WordLadder, and no one else.</p>

      <div className="actions">
        <button className="primary big" disabled={!ready} onClick={save}><Icon name="check" size={22} /> Save</button>
      </div>
    </section>
  );
}
