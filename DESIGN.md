# How Tcheru looks

Read outdoors, on cheap phones, sometimes in a panic. So: strong contrast, big words, one clear action.

## Colour

Plum and turquoise are Tcheru. Red, amber and green are verdicts and nothing else, so a colour always
means the same thing. The one exception is "I've been hacked", which is red because it is an emergency.

| Name | Value | Use |
| --- | --- | --- |
| Plum | `#2E0F38` | Headers, main buttons |
| Turquoise | `#57DCCB` | A guard that is on, the main button on plum |
| Orchid | `#F2A7CC` | The eye, and small accents on plum |
| Page, lilac | `#F7F1F9`, `#EBDDF0` | Background, quiet buttons |
| Red | `#B8112B` | Scam or danger |
| Amber | `#FFC533` | Suspicious, or a guard that needs fixing |
| Green | `#12704A` | Confirmed safe |

A verdict always has an icon and words too, for people who cannot tell the colours apart.

The values live in `src/lib/theme.ts` and again in `Ui.kt`. Change both.

## Type

Gabarito for headings, buttons and labels. The phone's own font for sentences.

## The flower

The eye keeps watch. Each petal is one guard: turquoise is on, a dashed outline is off, amber is broken.
It must always show the true state, never decoration alone. It is also the logo.

## The cloth

The leaf pattern comes from chitenge cloth. Use it on plum or red areas and as the woven edge under a
header. Never behind long text.

## The Stop screen

Solid red, full screen, its own pattern. Nothing else in the app looks like it.
