import { useId } from 'react';
import { StyleSheet, View } from 'react-native';
import Svg, { Circle, Defs, Path, Pattern, Rect } from 'react-native-svg';

import { color } from '@/lib/theme';

const leaves = 'M0 0C20.8 2.4 37.6 19.2 40 40C19.2 37.6 2.4 20.8 0 0ZM40 0C37.6 20.8 20.8 37.6 0 40C2.4 19.2 19.2 2.4 40 0Z';

/** Tcheru's cloth pattern: leaves that meet to make flowers, like printed chitenge. Fills its parent. */
export function Cloth({ leaf, dot, size = 40, opacity = 1 }: { leaf: string; dot?: string; size?: number; opacity?: number }) {
  const id = `cloth${useId().replace(/\W/g, '')}`;
  return (
    <View style={[StyleSheet.absoluteFill, { opacity }]} pointerEvents="none" accessible={false} importantForAccessibility="no-hide-descendants">
      <Svg width="100%" height="100%">
        <Defs>
          <Pattern id={id} width={size} height={size} viewBox="0 0 40 40" patternUnits="userSpaceOnUse">
            <Path d={leaves} fill={leaf} />
            {dot ? <Circle cx={20} cy={5} r={2.6} fill={dot} /> : null}
            {dot ? <Circle cx={5} cy={20} r={2.6} fill={dot} /> : null}
            {dot ? <Circle cx={35} cy={20} r={2.6} fill={dot} /> : null}
            {dot ? <Circle cx={20} cy={35} r={2.6} fill={dot} /> : null}
          </Pattern>
        </Defs>
        <Rect width="100%" height="100%" fill={`url(#${id})`} />
      </Svg>
    </View>
  );
}

/** The woven hem under every coloured header. */
export function Hem({ height = 20 }: { height?: number }) {
  return (
    <View style={{ height, backgroundColor: color.plumLight, overflow: 'hidden' }}>
      <Cloth leaf={color.turquoise} dot={color.orchid} size={height} />
    </View>
  );
}
