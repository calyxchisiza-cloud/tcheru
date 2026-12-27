import { router } from 'expo-router';
import { useState } from 'react';
import { Alert, Switch, View } from 'react-native';

import Guards, { type GuardId, type Language } from '@guards';
import { SiteList } from '@/components/site-list';
import { Button, Choices, Disc, Field, Group, Row, Screen, T } from '@/components/ui';
import { guardIcon, missing } from '@/lib/guards';
import { useGuards, useT } from '@/lib/state';
import { color, tone } from '@/lib/theme';

export default function Settings() {
  const { state, reload } = useGuards();
  const t = useT();
  const [name, setName] = useState(state.contactName);
  const [number, setNumber] = useState(state.contactNumber);
  const changed = name.trim() !== state.contactName || number.trim() !== state.contactNumber;

  const fix = (id: GuardId) => {
    const need = missing(state, id);
    if (need) Guards.requestAccess(need);
  };
  const toggle = (id: GuardId, on: boolean) => {
    Guards.setGuard(id, on);
    if (on) fix(id);
    reload();
  };
  const wipe = () =>
    Alert.alert(t('deleteAsk'), t('deleteBody'), [
      { text: t('cancel'), style: 'cancel' },
      {
        text: t('delete'),
        style: 'destructive',
        onPress: async () => {
          await Guards.deleteEverything();
          reload();
          router.dismissTo('/');
        },
      },
    ]);
  const section = { marginTop: 14 };

  return (
    <Screen inTabs back={false} title={t('settings')}>
      <T v="heading">{t('guards')}</T>
      <Group>
        {state.guards.map((g, i) => {
          const broken = g.enabled && !g.ready;
          const working = g.enabled && g.ready;
          return (
            <Row
              key={g.id}
              first={i === 0}
              ground={broken ? tone.amber.wash : undefined}
              left={
                <Disc
                  icon={guardIcon[g.id]}
                  fill={broken ? tone.amber.field : working ? color.turquoise : color.lilac}
                  ink={broken ? tone.amber.on : color.plum}
                />
              }
              title={t(`guard_${g.id}`)}
              body={broken ? t('guardNeeds') : t(`guard_${g.id}_b`)}
              onPress={broken ? () => fix(g.id) : undefined}
              right={
                // Share check only runs when the person asks for it, so there is nothing to turn off.
                g.id === 'share' ? <View /> : (
                  <Switch
                    accessibilityLabel={t(`guard_${g.id}`)}
                    value={g.enabled}
                    onValueChange={(on) => toggle(g.id, on)}
                    trackColor={{ true: color.plum, false: color.edge }}
                    thumbColor={g.enabled ? color.turquoise : color.white}
                  />
                )
              }
            />
          );
        })}
      </Group>
      <Button kind="secondary" icon="flask-conical" label={t('testLab')} onPress={() => router.push('/test')} />

      <View style={section}><SiteList detailed /></View>

      <T v="heading" style={section}>{t('contact')}</T>
      <T c={color.soft} style={{ marginTop: -8 }}>{t('contactBody')}</T>
      <Field label={t('contactName')} value={name} onChangeText={setName} autoComplete="off" />
      <Field label={t('contactNumber')} value={number} onChangeText={setNumber} keyboardType="phone-pad" autoComplete="off" />
      <Button
        disabled={!changed}
        icon={changed ? undefined : 'check'}
        label={changed || !state.contactNumber ? t('save') : t('saved')}
        onPress={() => {
          Guards.setContact(name, number);
          reload();
        }}
      />

      <T v="heading" style={section}>{t('language')}</T>
      <Choices<Language>
        label={t('language')}
        options={[{ key: 'ny', label: 'Chichewa' }, { key: 'en', label: 'English' }]}
        value={state.language}
        onChange={(l) => {
          Guards.setLanguage(l);
          reload();
        }}
      />

      <View style={{ gap: 10, marginTop: 24 }}>
        <Button kind="secondary" icon="refresh-cw" label={t('runSetup')} onPress={() => router.push('/setup')} />
        <Button kind="danger" icon="trash-2" label={t('deleteData')} onPress={wipe} />
      </View>
    </Screen>
  );
}
