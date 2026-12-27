import type { Verdict } from '@guards';

/**
 * Aubergine and turquoise belong to Tcheru. Red, amber and green are kept for verdicts, so a colour
 * always means the same thing. See DESIGN.md. Ui.kt holds the same values for the native warnings.
 */
export const color = {
  plum: '#2E0F38',
  plumLight: '#4A2158',
  onPlum: '#FFFFFF',
  onPlumSoft: '#DCC8E3',
  turquoise: '#57DCCB',
  orchid: '#F2A7CC',
  ink: '#24102B',
  soft: '#66526E',
  page: '#F7F1F9',
  card: '#FFFFFF',
  lilac: '#EBDDF0',
  line: '#E4D7E9',
  edge: '#B9A5C1',
  white: '#FFFFFF',
};

export const tone: Record<Verdict, { field: string; on: string; wash: string; ink: string }> = {
  red: { field: '#B8112B', on: '#FFFFFF', wash: '#FBE3E6', ink: '#9A0D23' },
  amber: { field: '#FFC533', on: '#2B1B00', wash: '#FFF0C9', ink: '#6B4700' },
  grey: { field: '#2E0F38', on: '#FFFFFF', wash: '#EBDDF0', ink: '#4A2158' },
  green: { field: '#12704A', on: '#FFFFFF', wash: '#DDF3E8', ink: '#0D5638' },
};
