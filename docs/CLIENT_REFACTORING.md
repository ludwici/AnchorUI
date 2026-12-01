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

### Implemented shared editor components

Both editors now delegate inspector row rendering, hitboxes, scroll state and geometry to `EditorInspector` and row construction to `EditorInspectorRows`. `EditorTarget` adapts the existing HUD/Screen mutation methods; `EditorAnchorController`, `EditorAnimationController`, and `EditorPropertyController` share operations. `EditorValueDialog` handles text, color, texture and numeric anchor input, including Screen-local state editing through a callback. `EditorPanel` shares drag geometry and clamping; `EditorSelection` shares reverse-order hit testing with container filtering.

Screen and HUD lifecycle, preview rendering, persisted positions, vanilla anchor support and Screen state previews remain separate. The editor screens still assemble their own inspector sections, toolbars and save/cancel workflow. New unit tests cover panel edges, hit order, row geometry, anchor options and animation actions. In-game visual/interaction QA remains required.

## 2. Shared layout and widget runtime

- Extract common scroll state, native scrollbar creation, offsets, hit testing and transform update from AnchorScreen/AnchorHudManager into a reusable controller. Preserve interactive screen event callbacks; HUD is display-only in gameplay.
- Extract the identical relevantLayoutHidden calculation into the layout utilities, then share the common layout input/result preparation where possible. Keep vanilla HUD anchors, document ownership and screen focus/popup/keyboard dispatch separate.
- Separate screen widget construction/reuse, template list expansion/reconciliation, rendering/input, and editing transaction. Do not expose private mutable state wholesale just to reduce file size.
- Separate HUD document composition/ownership, editor transaction/persistence and widget render lifecycle. Keep platform callbacks thin.

### Implemented shared runtime components

`client.layout.WidgetLayoutRuntime` prepares frame definitions, container layouts, item rules, visibility, padding, structural parents and clipping data for both hosts. Both apply the same resolved bounds and collapsed-child rules. Screen keeps its existing layout cache; HUD supplies vanilla reference frames and retains its existing validation and visibility lifecycle.

`WidgetScrollController` owns offsets, limits, native scroll panels, drag routing, wheel calculations and transformed clipping. Screen retains its `onChange` callback; gameplay HUD remains non-interactive outside editing. Template-list rebuilds restore offsets against the new limits. Tests cover offset retention/clamping, hidden-child policy and wheel axis behavior. Visual runtime QA is still required.

## 3. Resource access and performance

- Snapshot.screens() and Snapshot.huds() currently deep-copy all documents. Add targeted lookup, immutable ID views and cheap existence/revision accessors for callers that do not need documents. Keep defensive copies for mutable JSON and public snapshots; verify no aliasing with tests.
- Inspect per-frame calls to HUD document lookup and layout caches; profile before/after with representative HUDs and dynamic template lists. Do not claim performance gains from splitting files alone.
- Avoid premature rewrites of working layout/condition/animation engines. Refactor in separately testable commits on both loaders.

### Implemented targeted resource access

Screen/HUD ID sets and existence checks no longer copy documents. Targeted HUD reads copy only one document; metadata reads do not copy JSON. HUD rebuild selects only enabled documents while preserving ownership of widgets in disabled HUDs. Animation inspection copies only the relevant animation array. Screen template expansion shares one defensive export per rebuild. Snapshot and revision are published together. Bulk document access still returns isolated copies. Existing layout caches and the public JSON format are unchanged. No measured FPS or allocation improvement is claimed without profiling.

## Acceptance

Build and JUnit pass on both branches; demo resources remain optional; no changes to JSON semantics, public extension contracts, editor appearance, persisted overrides or runtime event ordering unless separately approved. In-game testing is required for visual and mouse/keyboard behavior.

## Stage 4 — Screen runtime composition

AnchorScreen retains Minecraft lifecycle, resource reload, public editor operations and event orchestration. Package-private ScreenWidgetManager owns the widget registry, declaration, factory calls and reuse; TemplateListController expands and watches dynamic rows. ScreenLayout owns layout/cache/scroll state; ScreenAnimations owns animation tracks and size transitions; ScreenHitTesting shares transformed hit tests; ScreenRenderer renders widgets, clips, popups and tooltips; ScreenInputHandler handles pointer, hover and focus traversal. ScreenEditorSession owns persisted/preview offsets, save/cancel and temporary state. Public screen signatures and JSON format remain unchanged. Regression tests cover editor session isolation, cancel and failed save. Visual QA is still required.

## Stage 5 — HUD runtime composition

AnchorHudManager coordinates gameplay visibility, world/size/revision rebuilds, and public editor operations. Package-private HudDocumentManager owns document selection, test groups, ownership and declarations; HudWidgetManager creates and registers widgets; HudLayout owns vanilla references, visibility, layout and scroll; HudAnimations and HudRenderer handle animation state, drawing and render failures; HudEditorSession owns global/scoped persistence and transactions. Existing API and JSON format remain unchanged. Final manual QA is deferred until all stages finish: [final regression checklist](QA_FINAL_REFACTORING.md).

## Stage 6 — static runtime audit and targeted optimizations

- HUD and Screen share `WidgetVisibility`: parent-first condition evaluation, preserving the distinction between allowed input and the widget's base active flag. One scratch map replaces two.
- Collapsed-child detection compares current membership with the last resolved set without allocating temporary hidden/parent/result collections each frame. A relayout remains conditional on a change.
- Literal Template List items are expanded on rebuild but no longer polled each frame; ordinary live bound providers keep the existing polling semantics.
- Screen widget construction reuses the already resolved source style when there is no appearance override. Shared animation JSON is serialized once per rebuild; animation reuse also requires the same WidgetContext, preventing stale binding references after widget recreation. Retained template widgets keep their animation state.
- Animation updates avoid empty temporary maps; equal watched JSON values keep the existing isolated snapshot rather than copying it again.

Remaining candidates to measure before further changes: shared render pose/scissor/opacity helper (different exception and popup semantics), incremental inspector row caching (live values and hitboxes), revision-aware list comparison without redundant JSON copies (provider API isolation), layout preparation parsing and optional HUD built-in layout cache. Do not throttle live providers, alter custom layout behavior or introduce shared mutable JSON merely to reduce allocations. These are static findings, not measured FPS or frame-time improvements. Final runtime and performance verification: [QA_FINAL_REFACTORING.md](QA_FINAL_REFACTORING.md).
