import { useState } from 'react';
import { Switch, View } from 'react-native';

import Guards from '@guards';
import { Choices, Disc, Group, Row, Screen, T } from '@/components/ui';
import { useGuards, useT } from '@/lib/state';
import { color, tone } from '@/lib/theme';

type Caller = 'none' | 'grey' | 'amber';

export default function TestLab() {
  const { state, reload } = useGuards();
  const t = useT();
  const [busy, setBusy] = useState(false);
  const caller: Caller = state.test.call === 'grey' || state.test.call === 'amber' ? state.test.call : 'none';
  const { risky } = state.test;
  const money = state.guards.find((g) => g.id === 'money');

  const ready = !!money?.enabled && money.ready;

  const set = (c: Caller, r: boolean) => {
    setBusy(!Guards.setTest(c === 'none' ? null : c, r));
    reload();
  };

  const expect = caller === 'amber' || (caller === 'grey' && risky) ? 'labStop' : caller === 'grey' ? 'labReminder' : 'labQuiet';
  return (
    <Screen title={t('testLab')} note={t('labBody')}>
      <T v="heading">{t('labCall')}</T>
      <Choices<Caller>
        label={t('labCall')}
        options={[{ key: 'none', label: t('labNone') }, { key: 'grey', label: t('labGrey') }, { key: 'amber', label: t('labAmber') }]}
        value={caller}
        onChange={(c) => set(c, risky)}
      />
      <Group>
        <Row
          first
          title={t('labRisky')}
          right={
            <Switch
              accessibilityLabel={t('labRisky')}
              value={risky}
              onValueChange={(r) => set(caller, r)}
              trackColor={{ true: color.plum, false: color.edge }}
              thumbColor={risky ? color.turquoise : color.white}
            />
          }
        />
      </Group>
      <View accessibilityLiveRegion="polite">
        <Group>
          <Row
            first
            ground={ready && !busy ? undefined : tone.amber.wash}
            left={<Disc icon={ready && !busy ? (expect === 'labStop' ? 'octagon-alert' : 'eye') : 'triangle-alert'} fill={ready && !busy ? color.turquoise : tone.amber.field} />}
            title={busy ? t('labBusy') : ready ? t(expect) : t('labNeedsMoney')}
          />
        </Group>
      </View>
      <T v="small">{t('labPick')}</T>
      <T v="small">{t('labEnds')}</T>
    </Screen>
  );
}
