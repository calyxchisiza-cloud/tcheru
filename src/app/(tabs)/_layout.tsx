import { Redirect, Tabs } from 'expo-router';
import { StyleSheet, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { Icon, type IconName } from '@/components/icon';
import { useGuards, useT } from '@/lib/state';
import { color } from '@/lib/theme';

const tabIcon = (name: IconName) =>
  function TabIcon({ focused }: { focused: boolean }) {
    return (
      <View style={[s.pill, focused && s.pillOn]}>
        <Icon name={name} color={focused ? color.plum : color.soft} size={24} />
      </View>
    );
  };

export default function TabLayout() {
  const { state } = useGuards();
  const t = useT();
  const { bottom } = useSafeAreaInsets();
  if (!state.setupDone) return <Redirect href="/welcome" />;
  return (
    <Tabs
      screenOptions={{
        headerShown: false,
        tabBarActiveTintColor: color.plum,
        tabBarInactiveTintColor: color.soft,
        tabBarStyle: { backgroundColor: color.card, borderTopWidth: 0, elevation: 12, height: 72 + bottom, paddingTop: 8 },
        tabBarLabelStyle: { fontFamily: 'Gabarito', fontWeight: '600', fontSize: 13 },
        tabBarIconStyle: { width: 64, height: 32 },
        sceneStyle: { backgroundColor: color.page },
      }}>
      <Tabs.Screen name="index" options={{ title: t('tabHome'), tabBarIcon: tabIcon('house') }} />
      <Tabs.Screen name="apps" options={{ title: t('tabApps'), tabBarIcon: tabIcon('layout-grid') }} />
      <Tabs.Screen name="history" options={{ title: t('tabHistory'), tabBarIcon: tabIcon('history') }} />
      <Tabs.Screen name="settings" options={{ title: t('tabSettings'), tabBarIcon: tabIcon('settings') }} />
    </Tabs>
  );
}

const s = StyleSheet.create({
  pill: { width: 64, height: 32, borderRadius: 16, alignItems: 'center', justifyContent: 'center' },
  pillOn: { backgroundColor: color.turquoise },
});
