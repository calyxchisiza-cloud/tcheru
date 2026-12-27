import { Image } from 'react-native';

import { Disc } from './ui';

/** The real icon of an installed app. */
export function AppIcon({ uri, size = 48 }: { uri: string | null; size?: number }) {
  if (!uri) return <Disc icon="layout-grid" size={size} />;
  return <Image source={{ uri }} accessible={false} style={{ width: size, height: size, borderRadius: size * 0.22 }} />;
}
