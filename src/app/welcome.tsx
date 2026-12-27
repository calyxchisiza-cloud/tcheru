import { router } from 'expo-router';
import { ScrollView, StyleSheet, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import Guards, { type Language } from '@guards';
import { Cloth, Hem } from '@/components/cloth';
import { Rosette } from '@/components/rosette';
import { Button, Choices, T } from '@/components/ui';
import { useGuards, useT } from '@/lib/state';
import { color } from '@/lib/theme';

const open = { link: 'on', call: 'on', app: 'on', money: 'on', share: 'on' } as const;

export default function Welcome() {
  const { state, reload } = useGuards();
  const insets = useSafeAreaInsets();
  const t = useT();
  return (
    <ScrollView style={{ backgroundColor: color.plum }} contentContainerStyle={{ flexGrow: 1 }}>
      <View style={[s.cloth, { paddingTop: insets.top + 20 }]}>
        <Cloth leaf={color.plumLight} dot={color.orchid} size={64} />
        <View style={s.disc}><Rosette states={open} size={230} /></View>
      </View>
      <Hem height={24} />
      <View style={[s.words, { paddingBottom: insets.bottom + 20 }]}>
        <T v="display" c={color.white}>{t('welcomeTitle')}</T>
        <T c={color.onPlumSoft}>{t('welcomeBody')} {t('welcomePrivacy')}</T>
        <View style={{ flexGrow: 1 }} />
        <View style={s.sheet}>
          <T v="label">{t('chooseLanguage')}</T>
          <Choices<Language>
            label={t('chooseLanguage')}
            options={[{ key: 'ny', label: 'Chichewa' }, { key: 'en', label: 'English' }]}
            value={state.language}
            onChange={(l) => {
              Guards.setLanguage(l);
              reload();
            }}
          />
        </View>
        <Button kind="bright" label={t('start')} onPress={() => router.push('/setup')} />
      </View>
    </ScrollView>
  );
}

const s = StyleSheet.create({
  cloth: { alignItems: 'center', paddingBottom: 24, overflow: 'hidden' },
  disc: { width: 262, height: 262, borderRadius: 131, backgroundColor: color.plum, alignItems: 'center', justifyContent: 'center' },
  words: { flexGrow: 1, padding: 24, gap: 14 },
  sheet: { backgroundColor: color.page, borderRadius: 22, padding: 16, gap: 12 },
});
