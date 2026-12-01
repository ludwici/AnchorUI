# Refactoring plan — AnchorUI client

Audit of both Minecraft 1.21.1 branches. This is a staged plan; no runtime architecture changes are implied by the import cleanup.

| Class | Lines before import normalization |
| --- | ---: |
| AnchorScreen | 2032 |
| AnchorHudEditorScreen | 1752 |
| AnchorScreenEditorScreen | 1633 |
| AnchorHudManager | 1587 |

## 1. Shared editor components (highest priority)

- Introduce a small editor target adapter for selection, handles, settings, mutations, validation and save/cancel. Keep screen lifecycle and HUD ownership/vanilla references in distinct adapters.
- Share inspector row model, control rendering and hitbox generation (layout/appearance/reset), section/tab state, anchor editing, animation track actions, scrolling, texture/color/text input and panel drag/collapse.
- Prefer composition and small focused controllers over a giant common superclass. Reuse existing EditorDropdown, EditorInspectorButton, WidgetListPanel and the existing InspectorControls helpers rather than replacing them.
- Add tests for row positions/hitboxes, modified states, scroll preservation and action dispatch. Retest both editors at different GUI scales, state-dependent visibility, Save/Cancel and popup routing.

## 2. Shared layout and widget runtime

- Extract common scroll state, native scrollbar creation, offsets, hit testing and transform update from AnchorScreen/AnchorHudManager into a reusable controller. Preserve interactive screen event callbacks; HUD is display-only in gameplay.
- Extract the identical relevantLayoutHidden calculation into the layout utilities, then share the common layout input/result preparation where possible. Keep vanilla HUD anchors, document ownership and screen focus/popup/keyboard dispatch separate.
- Separate screen widget construction/reuse, template list expansion/reconciliation, rendering/input, and editing transaction. Do not expose private mutable state wholesale just to reduce file size.
- Separate HUD document composition/ownership, editor transaction/persistence and widget render lifecycle. Keep platform callbacks thin.

## 3. Resource access and performance

- Snapshot.screens() and Snapshot.huds() currently deep-copy all documents. Add targeted lookup, immutable ID views and cheap existence/revision accessors for callers that do not need documents. Keep defensive copies for mutable JSON and public snapshots; verify no aliasing with tests.
- Inspect per-frame calls to HUD document lookup and layout caches; profile before/after with representative HUDs and dynamic template lists. Do not claim performance gains from splitting files alone.
- Avoid premature rewrites of working layout/condition/animation engines. Refactor in separately testable commits on both loaders.

## Acceptance

Build and JUnit pass on both branches; demo resources remain optional; no changes to JSON semantics, public extension contracts, editor appearance, persisted overrides or runtime event ordering unless separately approved. In-game testing is required for visual and mouse/keyboard behavior.
