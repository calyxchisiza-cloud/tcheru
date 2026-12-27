import { Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';

import { GuardProvider } from '@/lib/state';
import { color } from '@/lib/theme';

// A notification can open an inner page directly, so keep Home underneath it.
export const unstable_settings = { initialRouteName: '(tabs)' };

export default function Layout() {
  return (
    <GuardProvider>
      <StatusBar style="light" />
      <Stack screenOptions={{ headerShown: false, contentStyle: { backgroundColor: color.page } }} />
    </GuardProvider>
  );
}
