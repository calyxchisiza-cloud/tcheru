import { useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';

import Guards from '@guards';
import { when } from '@/lib/format';
import { useT } from '@/lib/state';
import { tone } from '@/lib/theme';
import { Button, Disc, Group, Row, T } from './ui';
import { View } from 'react-native';

/** The list of real scam websites on this phone: how many, how fresh, and a way to fetch it. */
export function SiteList({ detailed }: { detailed?: boolean }) {
  const t = useT();
  const [list, setList] = useState(() => Guards.getSiteList());
  const [busy, setBusy] = useState(false);
  const [failed, setFailed] = useState(false);
  useFocusEffect(useCallback(() => {
    const read = () => setList(Guards.getSiteList());
    read();
    // The first download runs in the background straight after setup.
    const timer = setInterval(read, 4000);
    return () => clearInterval(timer);
  }, []));

  const update = async () => {
    setBusy(true);
    setFailed(false);
    const ok = await Guards.updateSiteList().catch(() => false);
    setFailed(!ok);
    setList(Guards.getSiteList());
    setBusy(false);
  };
  const empty = list.count === 0;
  return (
    <Group>
      <Row
        first
        left={<Disc icon={empty ? 'download' : 'globe'} fill={empty ? tone.amber.field : undefined} ink={empty ? tone.amber.on : undefined} />}
        title={empty ? t('sitesNone') : t('sites', list.count.toLocaleString('en-GB'))}
        body={empty ? t('sitesNoneBody') : t('sitesUpdated', when(list.updatedAt))}
      />
      {empty || detailed ? (
        <View style={{ paddingHorizontal: 16, paddingBottom: 16, gap: 10 }}>
          {failed ? <T v="small" c={tone.red.ink} accessibilityLiveRegion="polite">{t('sitesFailed')}</T> : null}
          <Button kind={empty ? 'primary' : 'secondary'} icon={empty ? 'download' : 'refresh-cw'} disabled={busy} label={busy ? t('sitesBusy') : t(empty ? 'sitesGet' : 'sitesUpdate')} onPress={update} />
          {detailed ? <T v="small">{t('sitesSource')}</T> : null}
        </View>
      ) : null}
    </Group>
  );
}
