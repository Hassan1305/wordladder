import { useProfile } from '../profile';
import { Icon } from './Icon';

/**
 * Shows judges (and curious users) where the hints came from. Toggle in settings.
 * on_device / in_cloud = AI, template = built-in, family = written by the family (My words).
 */
export function SourceBadge({ source }: { source?: string }) {
  const { profile } = useProfile();
  if (!source || !profile?.prefs.showSourceBadge) return null;
  const [icon, label] =
    source === 'on_device'
      ? (['phone', 'On device'] as const)
      : source === 'in_cloud'
        ? (['cloud', 'Cloud'] as const)
        : source === 'family'
          ? (['home', 'Family'] as const)
          : (['doc', 'Built-in'] as const);
  return (
    <span className={`badge badge-${source}`}>
      <Icon name={icon} size={15} />
      {label}
    </span>
  );
}
