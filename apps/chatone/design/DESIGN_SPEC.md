# ChatOne — design spec

Style: Material 3 Expressive (`MaterialExpressiveTheme`, `MotionScheme.expressive()`).
Reference look: Google Messages. English only.
CardContrast: 1

## Identity
- App icon: 7a "Two friends talking": two speech bubbles, saffron on cream. Background #FFF1DD, back bubble #E68A1E, front bubble #C4511A. The monochrome layer is the same two paths in one colour. Source: `icon/app-icon.svg`.
- Seed colour #E68A1E, Fidelity scheme (`picker/scheme.json`). Light primary #8C4F00, primaryContainer #E68A1E, tertiaryContainer #00ABE9. Light background #FFF8F5, dark background #1A120B.
- Font: Roboto Flex variable (wght 400–760). Headline large is 34/760.

## Colour tokens (`ui/theme/Color.kt`)
- Bubbles: outgoing bubbleOut #E68A1E with text onBubbleOut #542D00. Incoming bubbleIn #F6E5D9 (light), #312820 (dark), #262626 (pure black).
- Read ticks: readTick #003B54. Failed message: colorScheme.error.
- Pure black ladder (Dec 2026): page #000000, cards #1A1A1A (border #2E2E2E), raised controls #262626, highest #303030.
- Card contrast is fixed at level 1. There is no slider in the app.

## Layouts (Sushant's picks)
- **Home C (pinned row).** Top bar: "ChatOne", search, QR. Below it, filter chips All / Unread / Groups / Personal, then a Message requests row and an Archived row, then the chat list. A "New chat" extended FAB sits bottom right.
- **Chat B (with faces).** Top bar: back, avatar, name, and status (online, last seen or typing). Bubbles have a 20 dp radius with a 6 dp tail corner and are at most 520 dp wide. A date chip appears between days, and a reply quote shows inside the bubble. The input bar has the text field and a send button.
- Bottom bar: Chats · Starred · Settings. A navigation rail replaces it at 600 dp and wider.

## Motion
- Route changes use the tier-1 fade (AppNavTransitions). Predictive back uses the same fade.
- Setup guide next button: one M3E shape morphs every step (Pentagon → Cookie6 → Cookie9), with a full turn each step. It becomes a circle with a tick on the last page.

## Mockups
`mockups/*.png`: 34 phone screens plus dark and pure black renders. The clickable prototype is in `../blueprint/prototype/`.
