import { router, useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';
import { ActivityIndicator } from 'react-native';

import Guards, { type AppReport } from '@guards';
import { AppIcon } from '@/components/app-icon';
import { Group, Row, Screen, T, VerdictDisc } from '@/components/ui';
import { isWarning } from '@/lib/guards';
import { useT } from '@/lib/state';
import { color } from '@/lib/theme';

export default function Apps() {
  const t = useT();
  const [apps, setApps] = useState<AppReport[] | null>(null);
  const [failed, setFailed] = useState(false);

  useFocusEffect(
    useCallback(() => {
      let live = true;
      Guards.listApps()
        .then((a) => live && setApps(a))
        .catch(() => live && setFailed(true));
      return () => {
        live = false;
      };
    }, []),
  );

  const risky = apps?.filter(isWarning) ?? [];
  const money = apps?.filter((a) => !isWarning(a) && a.isMoneyApp) ?? [];
  const rest = apps?.filter((a) => !isWarning(a) && !a.isMoneyApp) ?? [];
  const list = (items: AppReport[]) => (
    <Group>
      {items.map((a, i) => (
        <Row
          key={a.pkg}
          first={i === 0}
          left={<AppIcon uri={a.icon} />}
          title={a.name}
          body={isWarning(a) ? a.reasons[0]?.text : undefined}
          right={a.verdict === 'grey' ? undefined : <VerdictDisc verdict={a.verdict} size={34} />}
          onPress={() => router.push({ pathname: '/apps/[pkg]', params: { pkg: a.pkg } })}
        />
      ))}
    </Group>
  );

  return (
    <Screen inTabs back={false} title={t('apps')} note={apps && !risky.length ? t('appsNoneRisky') : undefined}>
      {failed ? <T>{t('loadFailed')}</T> : apps === null ? (
        <>
          <ActivityIndicator size="large" color={color.plum} style={{ marginTop: 40 }} />
          <T style={{ textAlign: 'center' }}>{t('loading')}</T>
        </>
      ) : apps.length === 0 ? <T>{t('appsEmpty')}</T> : (
        <>
          {risky.length ? <T v="heading">{t('appsRisk')}</T> : null}
          {risky.length ? list(risky) : null}
          {money.length ? <T v="heading" style={{ marginTop: risky.length ? 12 : 0 }}>{t('appsMoney')}</T> : null}
          {money.length ? <T c={color.soft} style={{ marginTop: -8 }}>{t('appsMoneyBody')}</T> : null}
          {money.length ? list(money) : null}
          {rest.length ? <T v="heading" style={{ marginTop: 12 }}>{t('appsOther')}</T> : null}
          {rest.length ? list(rest) : null}
        </>
      )}
    </Screen>
  );
}
