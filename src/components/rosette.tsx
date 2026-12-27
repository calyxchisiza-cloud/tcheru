import { useEffect } from 'react';
import { AccessibilityInfo, Animated, Easing, StyleSheet, View, useAnimatedValue } from 'react-native';
import Svg, { Circle, G, Path } from 'react-native-svg';

import type { GuardId } from '@guards';
import { color, tone } from '@/lib/theme';
import { iconPaths, } from './icon-paths';
import type { IconName } from './icon';

export type PetalState = 'on' | 'off' | 'broken';

/** One petal for each guard, always in the same place. */
export const petals: { id: GuardId; icon: IconName }[] = [
  { id: 'money', icon: 'wallet' },
  { id: 'call', icon: 'phone' },
  { id: 'app', icon: 'layout-grid' },
  { id: 'share', icon: 'message-square-text' },
  { id: 'link', icon: 'link' },
];

const petal = 'M120 78C100 66 84 46 88 26C91 11 105 4 120 4C135 4 149 11 152 26C156 46 140 66 120 78Z';
const almond = 'M86 120C96 104 108 98 120 98C132 98 144 104 154 120C144 136 132 142 120 142C108 142 96 136 86 120Z';

/**
 * The mark of Tcheru, "alert": an open eye inside a cloth flower. It is also the status display,
 * because each petal is one guard and only fills in while that guard is really working.
 */
export function Rosette({ states, size, ground = color.plum }: { states: Record<GuardId, PetalState>; size: number; ground?: string }) {
  const bloom = useAnimatedValue(1);
  const lid = useAnimatedValue(1);
  const working = Object.values(states).filter((s) => s === 'on').length;

  // Opens once on arrival and again whenever a guard starts or stops.
  useEffect(() => {
    let live = true;
    AccessibilityInfo.isReduceMotionEnabled().then((still) => {
      if (still || !live) return;
      bloom.setValue(0);
      const blink = (delay: number) => [
        Animated.timing(lid, { toValue: 0.08, duration: 90, delay, useNativeDriver: true }),
        Animated.timing(lid, { toValue: 1, duration: 220, easing: Easing.out(Easing.exp), useNativeDriver: true }),
      ];
      Animated.sequence([
        Animated.timing(bloom, { toValue: 1, duration: 650, easing: Easing.out(Easing.exp), useNativeDriver: true }),
        ...blink(150),
        ...blink(90),
      ]).start();
    });
    return () => {
      live = false;
      bloom.stopAnimation();
      lid.stopAnimation();
      bloom.setValue(1);
      lid.setValue(1);
    };
  }, [working, bloom, lid]);

  const turn = bloom.interpolate({ inputRange: [0, 1], outputRange: ['-28deg', '0deg'] });
  const grow = bloom.interpolate({ inputRange: [0, 1], outputRange: [0.86, 1] });

  return (
    <View style={{ width: size, height: size }} accessible={false} importantForAccessibility="no-hide-descendants">
      <Animated.View style={[StyleSheet.absoluteFill, { transform: [{ rotate: turn }, { scale: grow }] }]}>
        <Svg width={size} height={size} viewBox="0 0 240 240">
          {petals.map(({ id, icon }, i) => {
            const angle = i * 72;
            const s = states[id];
            const fill = s === 'on' ? color.turquoise : s === 'broken' ? tone.amber.field : 'none';
            const ink = s === 'off' ? color.onPlumSoft : color.plum;
            return (
              <G key={id} rotation={angle} origin="120, 120">
                <Path d={petal} fill={fill} stroke={s === 'off' ? color.onPlumSoft : fill} strokeWidth={2.5} strokeDasharray={s === 'off' ? '5 6' : undefined} />
                {/* Turned back so every picture stays upright. */}
                <G rotation={-angle} origin="120, 34">
                  <G transform="translate(104.4 18.4) scale(1.3)">
                    <Path d={iconPaths[icon]} fill="none" stroke={ink} strokeWidth={2} strokeLinecap="round" strokeLinejoin="round" />
                  </G>
                </G>
              </G>
            );
          })}
          <Circle cx={120} cy={120} r={44} fill={color.orchid} stroke={ground} strokeWidth={5} />
        </Svg>
      </Animated.View>
      <Animated.View style={[StyleSheet.absoluteFill, { transform: [{ scaleY: lid }] }]}>
        <Svg width={size} height={size} viewBox="0 0 240 240">
          <Path d={almond} fill={color.white} />
          <Circle cx={120} cy={120} r={17} fill={color.plum} />
          <Circle cx={126} cy={113} r={5} fill={color.white} />
        </Svg>
      </Animated.View>
    </View>
  );
}
