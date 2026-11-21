import { useProfile } from '../profile';

/** Shows judges (and curious users) where inference ran. Toggle in settings. */
export function SourceBadge({ source }: { source?: string }) {
  const { profile } = useProfile();
  if (!source || !profile?.prefs.showSourceBadge) return null;
  const label =
    source === 'on_device' ? '📱 On device' : source === 'in_cloud' ? '☁️ Cloud' : '📄 Built-in template';
  return <span className={`badge badge-${source}`}>{label}</span>;
}
