import { createContext, useContext } from 'react';
import type { Prefs, Profile } from './data/store';

export interface ProfileCtx {
  profile: Profile | null;
  setPrefs: (p: Prefs) => void;
}

export const ProfileContext = createContext<ProfileCtx>({ profile: null, setPrefs: () => {} });
export const useProfile = () => useContext(ProfileContext);
