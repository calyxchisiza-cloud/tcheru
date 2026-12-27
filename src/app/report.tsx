import { router } from 'expo-router';
import { useState } from 'react';

import Guards from '@guards';
import { Button, Choices, Field, Screen, T, VerdictDisc } from '@/components/ui';
import { useT } from '@/lib/state';
import { color } from '@/lib/theme';

type Type = 'number' | 'link' | 'message';
const kinds = ['money', 'pin', 'job', 'prize', 'other'] as const;
type Kind = (typeof kinds)[number];

const looksRight: Record<Type, (v: string) => boolean> = {
  number: (v) => v.replace(/\D/g, '').length >= 9,
  link: (v) => /^(https?:\/\/)?[^\s/]+\.[^\s/.]{2,}/i.test(v.trim()),
  message: (v) => v.trim().length > 0,
};

export default function Report() {
  const t = useT();
  const [type, setType] = useState<Type>('number');
  const [value, setValue] = useState('');
  const [kind, setKind] = useState<Kind>('money');
  const [error, setError] = useState('');
  const [sent, setSent] = useState(false);

  if (sent) {
    return (
      <Screen back={false} title={t('reportThanks')} footer={<Button icon="check" label={t('next')} onPress={() => router.dismissTo('/')} />}>
        <VerdictDisc verdict="green" size={84} />
        <T v="heading">{t(type === 'number' ? 'reportThanksNumber' : type === 'link' ? 'reportThanksLink' : 'reportThanksMessage')}</T>
      </Screen>
    );
  }

  const save = async () => {
    if (!looksRight[type](value)) {
      setError(t(type === 'number' ? 'reportBadNumber' : type === 'link' ? 'reportBadLink' : 'reportBadMessage'));
      return;
    }
    try {
      await Guards.addReport(type, value, kind);
      setSent(true);
    } catch {
      setError(t('loadFailed'));
    }
  };

  return (
    <Screen title={t('report')} note={t('reportWhat')} footer={<Button icon="flag" label={t('reportSend')} onPress={save} />}>
      <Choices<Type>
        label={t('reportWhat')}
        options={[{ key: 'number', label: t('typeNumber'), icon: 'phone' }, { key: 'link', label: t('typeLink'), icon: 'link' }, { key: 'message', label: t('typeMessage'), icon: 'message-square-text' }]}
        value={type}
        onChange={(k) => {
          setType(k);
          setValue('');
          setError('');
        }}
      />
      <Field
        key={type}
        label={t(type === 'number' ? 'inputNumber' : type === 'link' ? 'inputLink' : 'inputMessage')}
        value={value}
        onChangeText={(v) => {
          setValue(v);
          setError('');
        }}
        error={error}
        keyboardType={type === 'number' ? 'phone-pad' : type === 'link' ? 'url' : 'default'}
        autoCapitalize={type === 'message' ? 'sentences' : 'none'}
        autoCorrect={false}
        multiline={type === 'message'}
      />
      <T v="heading">{t('reportKind')}</T>
      <Choices<Kind> label={t('reportKind')} options={kinds.map((k) => ({ key: k, label: t(`kind_${k}`) }))} value={kind} onChange={setKind} />
      <T v="small" c={color.soft}>{t('reportLocal')}</T>
    </Screen>
  );
}
