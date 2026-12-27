import { router } from 'expo-router';
import { Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import Guards from '@guards';
import { Cloth, Hem } from '@/components/cloth';
import { Icon } from '@/components/icon';
import { Rosette } from '@/components/rosette';
import { SiteList } from '@/components/site-list';
import { Button, Disc, Group, Row, T, VerdictDisc } from '@/components/ui';
import { when } from '@/lib/format';
import { isWarning, petalStates, summary } from '@/lib/guards';
import { useGuards, useHistory, useT } from '@/lib/state';
import { color, tone } from '@/lib/theme';

const WEEK = 7 * 24 * 60 * 60 * 1000;

export default function Home() {
  const { state, reload } = useGuards();
  const { events, readAt } = useHistory();
  const insets = useSafeAreaInsets();
  const t = useT();

  const { status, on, total } = summary(state);
  const title = status === 'on' ? t('homeOn') : status === 'part' ? t('homePart', on, total) : t('homeOff');
  const body = t(status === 'on' ? 'homeOnBody' : status === 'part' ? 'homePartBody' : 'homeOffBody');
  const since = readAt - WEEK;
  const week = events?.filter((e) => e.at > since) ?? [];
  const warnings = events?.filter(isWarning) ?? [];

  return (
    <ScrollView style={{ backgroundColor: color.page }} contentContainerStyle={{ paddingBottom: 28 }}>
      <View style={[s.hero, { paddingTop: insets.top + 12 }]}>
        <Cloth leaf={color.white} opacity={0.05} size={64} />
        <View style={s.bar}>
          <T v="heading" c={color.turquoise}>Tcheru</T>
          <Pressable
            accessibilityRole="button"
            accessibilityLabel={t('language')}
            android_ripple={{ color: '#FFFFFF33', borderless: true }}
            onPress={() => {
              Guards.setLanguage(state.language === 'ny' ? 'en' : 'ny');
              reload();
            }}
            style={s.lang}>
            <Icon name="languages" color={color.white} size={20} />
            <T v="label" c={color.white}>{state.language === 'ny' ? 'English' : 'Chichewa'}</T>
          </Pressable>
        </View>
        <View style={s.mark}>
          <Rosette states={petalStates(state)} size={248} />
        </View>
        <T v="display" c={color.white} style={s.center}>{title}</T>
        <T c={color.onPlumSoft} style={s.center}>{body}</T>
        {status !== 'on' ? (
          <View style={{ marginTop: 14 }}>
            <Button kind="bright" icon="shield-check" label={t('fix')} onPress={() => router.push('/settings')} />
          </View>
        ) : null}
      </View>
      <Hem height={24} />

      <View style={s.content}>
        <Pressable accessibilityRole="button" onPress={() => router.push('/check')} android_ripple={{ color: color.lilac }} style={s.check}>
          <View style={{ flex: 1, gap: 2 }}>
            <T v="heading">{t('check')}</T>
            <T c={color.soft}>{t('checkSub')}</T>
          </View>
          <Disc icon="search" fill={color.turquoise} size={54} />
        </Pressable>

        <View style={s.clip}>
          <Pressable accessibilityRole="button" onPress={() => router.push('/hacked')} android_ripple={{ color: '#FFFFFF33' }} style={s.urgent}>
            <Icon name="siren" color={color.white} size={34} />
            <View style={{ flex: 1 }}>
              <T v="heading" c={color.white}>{t('hackedButton')}</T>
              <T c={color.white}>{t('hackedSub')}</T>
            </View>
            <Icon name="chevron-right" color={color.white} size={24} />
          </Pressable>
        </View>

        <Group>
          <Row first left={<Disc icon="flag" />} title={t('report')} body={t('reportSub')} onPress={() => router.push('/report')} />
        </Group>

        <T v="heading" style={s.section}>{t('recent')}</T>
        {events && week.length ? <T c={color.soft} style={{ marginTop: -8 }}>{t('week', week.length, week.filter(isWarning).length)}</T> : null}
        {warnings.length ? (
          <Group>
            {warnings.slice(0, 3).map((e, i) => (
              <Row key={e.id} first={i === 0} left={<VerdictDisc verdict={e.verdict} />} title={e.subject} body={`${e.detail.split('\n')[0]}\n${when(e.at)}`} />
            ))}
            <Row title={t('seeAll')} onPress={() => router.push('/history')} />
          </Group>
        ) : events ? <T>{t('recentNone')}</T> : null}

        <View style={s.section}><SiteList /></View>
      </View>
    </ScrollView>
  );
}

const s = StyleSheet.create({
  hero: { backgroundColor: color.plum, paddingHorizontal: 20, paddingBottom: 28, gap: 8, overflow: 'hidden' },
  bar: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  lang: { flexDirection: 'row', gap: 8, alignItems: 'center', minHeight: 48 },
  mark: { alignItems: 'center', marginTop: 4, marginBottom: 10 },
  center: { textAlign: 'center' },
  content: { padding: 20, gap: 14 },
  check: { flexDirection: 'row', alignItems: 'center', gap: 14, backgroundColor: color.card, borderRadius: 22, borderWidth: 2, borderColor: color.plum, padding: 18 },
  clip: { borderRadius: 22, overflow: 'hidden' },
  urgent: { flexDirection: 'row', alignItems: 'center', gap: 16, backgroundColor: tone.red.field, padding: 20 },
  section: { marginTop: 14 },
});
