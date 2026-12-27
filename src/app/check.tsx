import { useState } from 'react';

import Guards from '@guards';
import { Button, Field, Screen } from '@/components/ui';
import { useT } from '@/lib/state';

export default function Check() {
  const t = useT();
  const [text, setText] = useState('');
  return (
    <Screen
      title={t('check')}
      note={t('checkBody')}
      footer={<Button icon="search" disabled={!text.trim()} label={t('checkButton')} onPress={() => Guards.checkText(text)} />}>
      <Field label={t('checkLabel')} value={text} onChangeText={setText} multiline autoFocus autoCorrect={false} />
    </Screen>
  );
}
