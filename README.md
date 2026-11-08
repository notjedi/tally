# Tally

An Android expense tracker that treats splits as first-class: mark a transaction as split, then attribute incoming money to one or many splits. Budgets count only your share.

Kotlin · Jetpack Compose · Material 3 foundations with a custom theme.

**Status: Phase 1 (core ledger) complete.**

- Log expenses, income and transfers with a calculator keypad.
- Browse Activity by day, with search and filters.
- Home shows the month at a glance.
- Manage accounts, categories, people and shops.
- Optional contacts sync, with a switch to hide person photos.

Splits arrive in Phase 2.

## Mockups

Figma source: [Tally — Expense Tracker (Android)](https://www.figma.com/design/lPlQH8eXMO50cqQ4uCb9m4)

| | | | | |
|---|---|---|---|---|
| ![Home](docs/mockups/01-home.png) | ![Activity](docs/mockups/02-activity.png) | ![Mark as split](docs/mockups/03-mark-as-split.png) | ![Split transaction](docs/mockups/04-split-transaction.png) | ![Attribute incoming](docs/mockups/05-attribute-incoming.png) |
| ![Splits](docs/mockups/06-splits.png) | ![Plan](docs/mockups/07-plan.png) | ![Insights](docs/mockups/08-insights-ask-tally.png) | ![Add](docs/mockups/09-add-transaction.png) | ![Home dark](docs/mockups/10-home-dark.png) |

These PNGs are low-resolution previews. The Figma file is the source of truth.

## Modules

```
:app                   Hilt, navigation, tab shell, undo snackbar, first-run seeding
:core:model            pure Kotlin: Money, keypad maths, periods, drafts, aliases
:core:database         Room schema, DAOs, full-text search, balance view
:core:data             repositories, use cases, formatter, contacts sync logic
:core:contacts         Android contacts reader, avatar store, weekly sync worker
:core:designsystem     tokens, fonts, icons, components
:core:ui               model-aware UI helpers (amounts, avatars, rows)
:core:testing          sample data for tests and previews
:feature:home          month hero, recent
:feature:activity      paged list by day, search, filters
:feature:transaction   add/edit keypad screen, detail
:feature:settings      currency, month start, accounts, categories, contacts
:feature:counterparty  people & shops, identifiers, merge, contact link
build-logic/           convention plugins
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
