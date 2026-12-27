import { router } from 'expo-router';
import { useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';

import { Button, Disc, Screen, T } from '@/components/ui';
import { useT } from '@/lib/state';
import { color, tone } from '@/lib/theme';

const steps = ['h1', 'h2', 'h3', 'h4', 'h5', 'h6'] as const;
const icons = { h1: 'phone-off', h2: 'snowflake', h3: 'wifi-off', h4: 'trash-2', h5: 'key-round', h6: 'landmark' } as const;

export default function Hacked() {
  const t = useT();
  const [done, setDone] = useState<string[]>([]);
  return (
    <Screen urgent title={t('hacked')} note={t('hackedBody')}>
      {steps.map((k, i) => {
        const on = done.includes(k);
        return (
          <View key={k} style={[s.step, on && s.done]}>
            <Pressable
              accessibilityRole="checkbox"
              accessibilityState={{ checked: on }}
              accessibilityLabel={`${i + 1}. ${t(k)}`}
              onPress={() => setDone(on ? done.filter((d) => d !== k) : [...done, k])}
              style={s.head}>
              <Disc icon={on ? 'check' : icons[k]} size={52} fill={on ? tone.green.field : tone.red.wash} ink={on ? color.white : tone.red.ink} />
              <T v="heading" style={{ flex: 1 }}>{`${i + 1}. ${t(k)}`}</T>
            </Pressable>
            <T>{t(`${k}b`)}</T>
            {k === 'h4' ? <Button kind="secondary" label={t('h4c')} onPress={() => router.push('/apps')} /> : null}
          </View>
        );
      })}
    </Screen>
  );
}

const s = StyleSheet.create({
  step: { backgroundColor: color.card, borderRadius: 22, padding: 18, gap: 10 },
  done: { backgroundColor: tone.green.wash },
  head: { flexDirection: 'row', alignItems: 'center', gap: 12, minHeight: 48 },
});
