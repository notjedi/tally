# Tally

An Android expense tracker that treats splits as first-class: mark a transaction as split, then attribute incoming money to one or many splits. Budgets count only your share.

Kotlin · Jetpack Compose · Material 3 foundations with a custom theme.

**Status: Phase 0** — project setup and design system only. The app opens a living style guide; no features yet.

## Mockups

Figma source: [Tally — Expense Tracker (Android)](https://www.figma.com/design/lPlQH8eXMO50cqQ4uCb9m4)

| | | | | |
|---|---|---|---|---|
| ![Home](docs/mockups/01-home.png) | ![Activity](docs/mockups/02-activity.png) | ![Mark as split](docs/mockups/03-mark-as-split.png) | ![Split transaction](docs/mockups/04-split-transaction.png) | ![Attribute incoming](docs/mockups/05-attribute-incoming.png) |
| ![Splits](docs/mockups/06-splits.png) | ![Plan](docs/mockups/07-plan.png) | ![Insights](docs/mockups/08-insights-ask-tally.png) | ![Add](docs/mockups/09-add-transaction.png) | ![Home dark](docs/mockups/10-home-dark.png) |

These PNGs are low-resolution previews. The Figma file is the source of truth.

## Modules

```
:app                 Phase 0: hosts the design-system gallery
:core:designsystem   tokens, fonts, icons, components
```

`core/designsystem`:

- `theme/Color.kt` — palette and semantic roles (`TallyColors`), light + dark
- `theme/Type.kt` — Bricolage Grotesque, Geist, Geist Mono, Instrument Serif type scale
- `theme/Dimens.kt` — radii and spacing
- `theme/TallyTheme.kt` — `TallyTheme { }`, also maps to Material 3
- `icon/TallyIcons.kt` — stroke icon set
- `component/` — pills, tiles, avatars, buttons, cards, transaction row, segmented control, chips, switch, search field, keypad, meters, tally ticks, budget ring, day bar chart, bottom bar, Ask Tally chat (card + full-screen: bubbles, answer, suggestions, thinking dots, input bar)

Design rules:

- Lime is the one loud colour.
- Lilac always means splits.
- Mint means money in, Tomato means over budget.
- No dynamic colour.

## Build

Requires JDK 17+ and Android SDK platform 36.1.

```bash
./gradlew :app:assembleDebug
```

```bash
./gradlew test
```

Screenshot tests (Roborazzi on Robolectric) render the gallery in light and dark to `app/src/test/screenshots/`. To re-record them:

```bash
./gradlew :app:testDebugUnitTest -Proborazzi.record=true
```

Note: GraalVM's `jlink` breaks AGP's JDK-image step. Use a standard JDK such as Temurin, Corretto or the Android Studio JBR.

## Licences

- Fonts are SIL Open Font License 1.1. See `docs/licenses/`.
- Icon geometry is based on [Lucide](https://lucide.dev) (ISC).
