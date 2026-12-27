import { useState } from 'react';

import { Choices, Group, Row, Screen, T, VerdictDisc } from '@/components/ui';
import { when } from '@/lib/format';
import { isWarning } from '@/lib/guards';
import { useHistory, useT } from '@/lib/state';

export default function History() {
  const t = useT();
  const { events, failed } = useHistory();
  const [show, setShow] = useState<'warnings' | 'all'>('warnings');
  const list = events?.filter((e) => show === 'all' || isWarning(e)).slice(0, 200) ?? [];
  return (
    <Screen inTabs back={false} title={t('history')}>
      <Choices
        label={t('history')}
        options={[{ key: 'warnings', label: t('historyWarnings'), icon: 'triangle-alert' }, { key: 'all', label: t('historyAll') }]}
        value={show}
        onChange={setShow}
      />
      {failed ? <T>{t('loadFailed')}</T> : events === null ? null : list.length === 0 ? (
        <T style={{ marginTop: 8 }}>{t(events.length === 0 ? 'historyEmpty' : 'historyNoWarnings')}</T>
      ) : (
        <Group>
          {list.map((e, i) => (
            <Row
              key={e.id}
              first={i === 0}
              left={<VerdictDisc verdict={e.verdict} />}
              title={e.subject}
              body={[e.detail, `${t(`guard_${e.guard}`)}, ${when(e.at)}`].filter(Boolean).join('\n')}
            />
          ))}
        </Group>
      )}
    </Screen>
  );
}
