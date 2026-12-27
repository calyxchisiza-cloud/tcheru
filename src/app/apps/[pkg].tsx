import { useLocalSearchParams } from 'expo-router';
import { useCallback, useEffect, useState } from 'react';
import { AppState, StyleSheet, Switch, View } from 'react-native';

import Guards, { type AppReport } from '@guards';
import { AppIcon } from '@/components/app-icon';
import { Icon } from '@/components/icon';
import { Button, Disc, Group, Row, Screen, T, goBack, verdictIcon } from '@/components/ui';
import { when } from '@/lib/format';
import { isWarning } from '@/lib/guards';
import { useT } from '@/lib/state';
import { color, tone } from '@/lib/theme';

export default function CaseFile() {
  const { pkg } = useLocalSearchParams<{ pkg: string }>();
  const t = useT();
  const [app, setApp] = useState<AppReport | null | undefined>(undefined);

  const load = useCallback(() => {
    Guards.getApp(pkg).then(setApp).catch(() => setApp(null));
  }, [pkg]);

  // Read again after Android's remove screen closes.
  useEffect(() => {
    load();
    const sub = AppState.addEventListener('change', (s) => s === 'active' && load());
    return () => sub.remove();
  }, [load]);

  if (app === undefined) return <Screen title={t('loading')} />;
  if (app === null) return <Screen title={t('appGone')} />;

  const risky = isWarning(app);
  const builtIn = Guards.isBuiltInMoneyApp(pkg);
  const look = tone[app.verdict];
  return (
    <Screen
      title={app.name}
      note={t('installed', when(app.installedAt))}
      header={<AppIcon uri={app.icon} size={72} />}
      footer={
        <>
          <Button icon="trash-2" kind={risky ? 'danger' : 'secondary'} label={t('removeApp')} onPress={() => Guards.uninstall(pkg)} />
          {risky ? <Button kind="secondary" label={t('keepApp')} onPress={goBack} /> : null}
        </>
      }>
      <Group>
        <View style={[s.verdict, { backgroundColor: look.field }]}>
          <Icon name={verdictIcon[app.verdict]} color={look.on} size={30} />
          <T v="heading" c={look.on}>{t(`verdict_${app.verdict}`)}</T>
        </View>
        {app.fromStore ? <Row first left={<Disc icon="check" size={40} />} title={t('appFromStore')} /> : null}
        {app.reasons.map((r) => (
          <Row
            key={r.text}
            left={<Disc size={40} icon={r.strong ? 'triangle-alert' : 'eye'} fill={r.strong ? look.wash : undefined} ink={r.strong ? look.ink : undefined} />}
            title={r.text}
          />
        ))}
        {app.reasons.length === 0 ? <Row left={<Disc icon="search" size={40} />} title={t('appNothing')} /> : null}
      </Group>
      <Group>
        <Row
          first
          left={<Disc icon="wallet" size={40} />}
          title={t('isMoney')}
          body={t(builtIn ? 'isMoneyBuiltIn' : 'isMoneyBody')}
          right={
            <Switch
              accessibilityLabel={t('isMoney')}
              disabled={builtIn}
              value={app.isMoneyApp}
              trackColor={{ true: color.plum, false: color.edge }}
              thumbColor={app.isMoneyApp ? color.turquoise : color.white}
              onValueChange={(on) => {
                Guards.setMoneyApp(pkg, on);
                setApp({ ...app, isMoneyApp: on });
              }}
            />
          }
        />
      </Group>
    </Screen>
  );
}

const s = StyleSheet.create({
  verdict: { flexDirection: 'row', alignItems: 'center', gap: 12, paddingHorizontal: 20, paddingVertical: 16 },
});
