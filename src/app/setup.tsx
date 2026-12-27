import { router } from 'expo-router';
import { useState } from 'react';
import { PermissionsAndroid, View } from 'react-native';

import Guards, { type Access, type GuardId } from '@guards';
import { Icon } from '@/components/icon';
import { Rosette } from '@/components/rosette';
import { Button, Group, Screen, T } from '@/components/ui';
import { needs, petalStates } from '@/lib/guards';
import { useGuards, useT } from '@/lib/state';
import type { StringKey } from '@/lib/strings';
import { color, tone } from '@/lib/theme';

const steps: Access[] = ['notifications', 'links', 'callerId', 'hangUp', 'overlay', 'usage', 'background'];

/** Android blocks these two for apps installed from outside a store until the person allows it. */
const canBeBlocked: Access[] = ['overlay', 'usage'];

async function ask(step: Access) {
  const runtime =
    step === 'notifications' ? PermissionsAndroid.PERMISSIONS.POST_NOTIFICATIONS
    : step === 'hangUp' ? 'android.permission.ANSWER_PHONE_CALLS' as const
    : null;
  if (!runtime) return Guards.requestAccess(step);
  const result = await PermissionsAndroid.request(runtime as Parameters<typeof PermissionsAndroid.request>[0]);
  // After two refusals Android stops asking, so open the settings page instead.
  if (result === PermissionsAndroid.RESULTS.NEVER_ASK_AGAIN) Guards.requestAccess(step);
}

export default function Setup() {
  const { state, reload } = useGuards();
  const t = useT();
  const [i, setI] = useState(0);
  const [tried, setTried] = useState<Access | null>(null);
  const total = steps.length + 1;
  const step = steps[i];
  // Petals fill in as each permission is allowed, so progress is something real.
  const progress = (
    <View style={{ alignItems: 'center', gap: 12, marginTop: -28, marginBottom: 8 }}>
      <Rosette states={petalStates(state, true)} size={176} />
      <View style={{ flexDirection: 'row', gap: 5, alignSelf: 'stretch' }} accessible accessibilityLabel={t('step', i + 1, total)}>
        {Array.from({ length: total }, (_, n) => (
          <View key={n} style={{ flex: 1, height: 6, borderRadius: 3, backgroundColor: n <= i ? color.turquoise : color.plumLight }} />
        ))}
      </View>
    </View>
  );

  if (!step) {
    const finish = () => {
      // A skipped step leaves its guard off, so the person is not nagged about it.
      const access = Guards.getState().access;
      for (const id of ['link', 'call', 'money', 'app'] as GuardId[]) Guards.setGuard(id, needs[id].every((a) => access[a]));
      Guards.startProtection();
      reload();
      router.dismissTo('/');
    };
    return (
      <Screen
        title={t('testTitle')}
        header={progress}
        footer={
          <>
            <Button kind="secondary" icon="link" label={t('testOpen')} onPress={() => Guards.testLink()} />
            <Button label={t('finish')} onPress={finish} />
          </>
        }>
        <T>{t('testBody')}</T>
      </Screen>
    );
  }

  const allowed = state.access[step];
  const next = () => setI(i + 1);
  return (
    <Screen
      title={t(`${step}Title` as StringKey)}
      header={progress}
      footer={
        allowed ? (
          <Button label={t('next')} onPress={next} />
        ) : (
          <>
            <Button
              label={t('allow')}
              onPress={async () => {
                await ask(step);
                setTried(step);
                reload();
              }}
            />
            <Button kind="quiet" label={t('skip')} onPress={next} />
          </>
        )
      }>
      <T>{t(`${step}Body` as StringKey)}</T>
      {allowed ? (
        <View style={{ flexDirection: 'row', gap: 10, alignItems: 'center' }} accessibilityLiveRegion="polite">
          <Icon name="badge-check" color={tone.green.field} size={28} />
          <T v="heading" c={tone.green.ink}>{t('done')}</T>
        </View>
      ) : null}
      {!allowed && tried === step && canBeBlocked.includes(step) ? (
        <Group style={{ padding: 18, gap: 10 }}>
          <T v="heading">{t('blockedHelp')}</T>
          <T c={color.soft}>{t('blockedBody')}</T>
          <Button kind="secondary" label={t('openSettings')} onPress={() => Guards.requestAccess('details')} />
        </Group>
      ) : null}
    </Screen>
  );
}
