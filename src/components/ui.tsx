import { router } from 'expo-router';
import type { ReactNode } from 'react';
import {
  KeyboardAvoidingView, Pressable, ScrollView, StyleSheet, Text, TextInput, View,
  type StyleProp, type TextInputProps, type TextProps, type ViewStyle,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import type { Verdict } from '@guards';
import { useT } from '@/lib/state';
import { color, tone } from '@/lib/theme';
import { Cloth, Hem } from './cloth';
import { Icon, type IconName } from './icon';

type Variant = 'display' | 'title' | 'heading' | 'label' | 'body' | 'small';

export function T({ v = 'body', c, style, ...rest }: TextProps & { v?: Variant; c?: string }) {
  const heading = v === 'display' || v === 'title' || v === 'heading';
  return <Text accessibilityRole={heading ? 'header' : undefined} {...rest} style={[type[v], c ? { color: c } : null, style]} />;
}

export const goBack = () => (router.canGoBack() ? router.back() : router.replace('/'));

/** A page with a coloured header and the woven hem beneath it. */
export function Screen({ title, note, back = true, urgent, header, footer, inTabs, children }: {
  title: string; note?: string; back?: boolean; urgent?: boolean; header?: ReactNode; footer?: ReactNode; inTabs?: boolean; children?: ReactNode;
}) {
  const insets = useSafeAreaInsets();
  const t = useT();
  const ground = urgent ? tone.red.field : color.plum;
  return (
    <KeyboardAvoidingView behavior="padding" style={s.screen}>
      <View style={[s.header, { paddingTop: insets.top + (back ? 4 : 20), backgroundColor: ground }]}>
        {urgent ? <Cloth leaf={color.white} opacity={0.09} size={56} /> : null}
        {back ? (
          <Pressable accessibilityRole="button" accessibilityLabel={t('back')} onPress={goBack} android_ripple={{ color: '#FFFFFF33', borderless: true, radius: 24 }} style={s.back}>
            <Icon name="arrow-left" color={color.white} size={26} />
          </Pressable>
        ) : null}
        {header}
        <T v="title" c={color.white}>{title}</T>
        {note ? <T c={urgent ? color.white : color.onPlumSoft}>{note}</T> : null}
      </View>
      {urgent ? null : <Hem />}
      <ScrollView keyboardShouldPersistTaps="handled" contentContainerStyle={[s.content, { paddingBottom: footer || inTabs ? 28 : insets.bottom + 32 }]}>
        {children}
      </ScrollView>
      {footer ? <View style={[s.footer, { paddingBottom: insets.bottom + 16 }]}>{footer}</View> : null}
    </KeyboardAvoidingView>
  );
}

const looks = {
  primary: { fill: color.plum, ink: color.white },
  bright: { fill: color.turquoise, ink: color.plum },
  secondary: { fill: color.lilac, ink: color.plum },
  quiet: { fill: 'transparent', ink: color.plum },
  quietOnPlum: { fill: 'transparent', ink: color.white },
  danger: { fill: tone.red.field, ink: color.white },
};

export function Button({ label, onPress, kind = 'primary', icon, disabled }: {
  label: string; onPress: () => void; kind?: keyof typeof looks; icon?: IconName; disabled?: boolean;
}) {
  const { fill, ink } = looks[kind];
  return (
    <View style={[s.buttonClip, disabled && s.disabled]}>
      <Pressable
        accessibilityRole="button"
        accessibilityState={{ disabled: !!disabled }}
        disabled={disabled}
        onPress={onPress}
        android_ripple={{ color: `${ink}33` }}
        style={[s.button, { backgroundColor: fill }]}>
        {icon ? <Icon name={icon} color={ink} size={22} /> : null}
        <T v="label" c={ink} style={s.buttonText}>{label}</T>
      </Pressable>
    </View>
  );
}

export function Group({ children, style }: { children: ReactNode; style?: StyleProp<ViewStyle> }) {
  return <View style={[s.group, style]}>{children}</View>;
}

/** The solid round picture that stands for a verdict or a kind of thing. */
export function Disc({ icon, fill = color.lilac, ink = color.plum, size = 46 }: { icon: IconName; fill?: string; ink?: string; size?: number }) {
  return (
    <View style={{ width: size, height: size, borderRadius: size / 2, backgroundColor: fill, alignItems: 'center', justifyContent: 'center' }}>
      <Icon name={icon} color={ink} size={size * 0.5} />
    </View>
  );
}

export function Row({ title, body, left, right, onPress, first, ground }: {
  title: string; body?: string; left?: ReactNode; right?: ReactNode; onPress?: () => void; first?: boolean; ground?: string;
}) {
  const inner = (
    <>
      {left}
      <View style={s.rowText}>
        <T v="label">{title}</T>
        {body ? <T v="small">{body}</T> : null}
      </View>
      {right ?? (onPress ? <Icon name="chevron-right" color={color.edge} size={22} /> : null)}
    </>
  );
  const base = [s.row, !first && s.rowLine, ground ? { backgroundColor: ground } : null];
  if (!onPress) return <View style={base}>{inner}</View>;
  return (
    <Pressable accessibilityRole="button" onPress={onPress} android_ripple={{ color: color.lilac }} style={base}>
      {inner}
    </Pressable>
  );
}

export const verdictIcon: Record<Verdict, IconName> = {
  red: 'octagon-alert', amber: 'triangle-alert', grey: 'circle-help', green: 'badge-check',
};

export function VerdictDisc({ verdict, size }: { verdict: Verdict; size?: number }) {
  const quiet = verdict === 'grey';
  return <Disc icon={verdictIcon[verdict]} size={size} fill={quiet ? color.lilac : tone[verdict].field} ink={quiet ? color.plum : tone[verdict].on} />;
}

export function Choices<K extends string>({ options, value, onChange, label }: {
  options: { key: K; label: string; icon?: IconName }[]; value: K | null; onChange: (k: K) => void; label: string;
}) {
  return (
    <View accessibilityRole="radiogroup" accessibilityLabel={label} style={s.choices}>
      {options.map((o) => {
        const on = o.key === value;
        const ink = on ? color.white : color.plum;
        return (
          <View key={o.key} style={s.choiceClip}>
            <Pressable
              accessibilityRole="radio"
              accessibilityState={{ checked: on }}
              onPress={() => onChange(o.key)}
              android_ripple={{ color: `${ink}33` }}
              style={[s.choice, on && s.choiceOn]}>
              {o.icon ? <Icon name={o.icon} color={ink} size={20} /> : null}
              <T v="label" c={ink}>{o.label}</T>
            </Pressable>
          </View>
        );
      })}
    </View>
  );
}

export function Field({ label, error, ...rest }: TextInputProps & { label: string; error?: string }) {
  return (
    <View style={s.field}>
      <T v="label">{label}</T>
      <TextInput
        accessibilityLabel={label}
        cursorColor={color.plum}
        selectionColor={color.turquoise}
        {...rest}
        style={[s.input, rest.multiline && s.inputTall, error ? { borderColor: tone.red.field } : null]}
      />
      {error ? <T v="small" c={tone.red.ink} accessibilityLiveRegion="polite">{error}</T> : null}
    </View>
  );
}

const face = 'Gabarito';
const type = StyleSheet.create({
  display: { fontFamily: face, fontSize: 40, lineHeight: 42, fontWeight: '900', letterSpacing: -0.6, color: color.ink },
  title: { fontFamily: face, fontSize: 32, lineHeight: 36, fontWeight: '700', letterSpacing: -0.4, color: color.ink },
  heading: { fontFamily: face, fontSize: 21, lineHeight: 26, fontWeight: '700', color: color.ink },
  label: { fontFamily: face, fontSize: 18, lineHeight: 23, fontWeight: '600', color: color.ink },
  body: { fontSize: 17, lineHeight: 25, color: color.ink },
  small: { fontSize: 15, lineHeight: 21, color: color.soft },
});

const s = StyleSheet.create({
  screen: { flex: 1, backgroundColor: color.page },
  header: { paddingHorizontal: 20, paddingBottom: 20, gap: 6, overflow: 'hidden' },
  back: { width: 48, height: 48, marginLeft: -11, alignItems: 'center', justifyContent: 'center' },
  content: { padding: 20, paddingTop: 24, gap: 14, flexGrow: 1 },
  footer: { paddingHorizontal: 20, paddingTop: 12, gap: 10, backgroundColor: color.page },
  disabled: { opacity: 0.45 },
  buttonClip: { borderRadius: 18, overflow: 'hidden' },
  button: { minHeight: 58, paddingHorizontal: 20, paddingVertical: 12, flexDirection: 'row', gap: 10, alignItems: 'center', justifyContent: 'center' },
  buttonText: { textAlign: 'center', flexShrink: 1 },
  group: { backgroundColor: color.card, borderRadius: 22, overflow: 'hidden' },
  row: { minHeight: 74, paddingHorizontal: 16, paddingVertical: 14, flexDirection: 'row', alignItems: 'center', gap: 14 },
  rowLine: { borderTopWidth: 1, borderTopColor: color.line },
  rowText: { flex: 1, gap: 2 },
  choices: { flexDirection: 'row', flexWrap: 'wrap', gap: 10 },
  choiceClip: { borderRadius: 16, overflow: 'hidden' },
  choice: { minHeight: 50, paddingHorizontal: 16, flexDirection: 'row', gap: 8, alignItems: 'center', backgroundColor: color.lilac },
  choiceOn: { backgroundColor: color.plum },
  field: { gap: 8 },
  input: { minHeight: 58, borderWidth: 2, borderColor: color.edge, borderRadius: 16, backgroundColor: color.card, paddingHorizontal: 16, fontSize: 18, color: color.ink },
  inputTall: { minHeight: 170, paddingTop: 16, textAlignVertical: 'top' },
});
