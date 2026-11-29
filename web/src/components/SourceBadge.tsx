import { useProfile } from '../profile';
import { Icon } from './Icon';

/** Shows judges (and curious users) where inference ran. Toggle in settings. */
export function SourceBadge({ source }: { source?: string }) {
  const { profile } = useProfile();
  if (!source || !profile?.prefs.showSourceBadge) return null;
  const on = source === 'on_device';
  const cloud = source === 'in_cloud';
  return (
    <span className={`badge badge-${source}`}>
      <Icon name={on ? 'phone' : cloud ? 'cloud' : 'doc'} size={15} />
      {on ? 'On device' : cloud ? 'Cloud' : 'Built-in'}
    </span>
  );
}
