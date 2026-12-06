# Final in-game regression checklist

Run after all six client refactoring stages, on Minecraft 1.21.1 **NeoForge and Fabric**. CI tests do not replace this checklist. Install the optional AnchorUI-Demos resource pack following [the installation guide](../examples/resourcepack/README.md). Back up existing local AnchorUI overrides, use a fresh test profile/world where possible, and record loader, GUI scale, reproduction steps and log for failures.

## Resource loading and lifecycle (stages 2–4)

- [ ] With no demo pack installed, check that no example HUDs/screens are present; enable the pack and use /anchorui screen list and /anchorui hud list. Test command completion and missing IDs.
- [ ] F3+T while an AnchorUI screen is open: update a resource and verify refresh, state preservation where compatible, focus, and no duplicate widgets/events. Disable and re-enable the pack.
- [ ] Open each regular screen using /anchorui screen open anchorui:<name>. Check at multiple GUI scales and after resizing the window.
- [ ] lifecycle_source_demo and lifecycle_target_demo: navigation, onOpen/onClose once, state handoff, focus restoration, Esc and inventory key. F8 entry/exit must not duplicate lifecycle events.
- [ ] ui_events_demo: click, hover enter/leave and onChange once; no clicks through popup or on hidden/disabled elements.
- [ ] ui_state_demo, conditional_content_demo, conditions: state changes, conditional visibility/enabled, parent visibility and state isolation in editor.
- [ ] ui_controls_demo and ui_controls_textured_demo: tabs, checkbox, switch, dropdown, popup priority and clipping, Tab/Shift+Tab, text focus and Esc.
- [ ] visual_demo, color_picker_demo, stage3_compact_demo: textures, alpha, text, nine-slice and progress bars.
- [ ] multi_anchor_demo, stack_layout_demo, advanced_layout_demo, hidden_space_policy_demo: anchors, stretch, rows/columns/grid/flex/wrap, parent transforms and collapsed/hidden children.
- [ ] auto_scroll_demo: both scroll axes, nested clipping, scrollbar drag, wheel priority, edge limits and transformed clicks.
- [ ] template_list_demo, template_grid_demo, template_java_demo: add/remove/reorder/change entries, stable keyed widgets, row events and parent references, scroll and focus retention after rebuild.
- [ ] stage5_animation_demo: open/close, hover/state/custom triggers, animated size/opacity, hitboxes, hidden animation completion.
- [ ] Run /anchorui test scene1 through scene15; compare with [TEST_SCENES.md](TEST_SCENES.md). Scenes 7, 8, 12 and 13 intentionally exercise error paths; verify diagnostic behavior rather than expecting clean scenes.

## HUD runtime (stages 2, 3 and 5)

- [ ] /anchorui test rpg on: health/hunger change, style and smooth progress; off hides it.
- [ ] /anchorui test hud1 on: anchors, cross-namespace HUD documents and templates; enable multiple groups to check composition then disable one.
- [ ] /anchorui test binding on: update player values and lists.
- [ ] /anchorui test conditions on: visibility and enabled conditions, collapse-hidden layout.
- [ ] /anchorui test vanilla on: check hotbar, health and effect references at different GUI scales, with extra hearts/effects and after resizing.
- [ ] /anchorui test animation on and /anchorui test pulse: animation and size transitions. Check ordinary HUD doesn't consume scroll/clicks outside editor.
- [ ] Hide GUI (F1), open chat and normal screens; compare HUD visibility with the intended policy. Leave and rejoin world; change dimension and reload resources.
- [ ] Enable several HUDs and open F8: all loaded HUD widgets are rendered and listed in the same custom-widget section; no document picker or Demo toggle. Select widgets from different namespaces and edit them without switching modes. Verify Place, Layout, Style, Anims and More receive clicks at different GUI scales. Save and reload to verify per-document persistence, and disable a test group to verify its widgets disappear.

## F8 editor (stage 1, screen and HUD)

- [ ] editor_components_demo and any HUD group: selection order, full bounds highlight, selecting nested parents, hidden state widgets not rendered/clickable but retained in list.
- [ ] Drag inspector and widget list, collapse and move them to screen edges, expand/clamp, reopen F8 to check position retention.
- [ ] Scroll inspector; edit a value with +/- and reset, verify scroll doesn't jump, modified highlight/reset availability correct; section collapse/expand and tabs.
- [ ] Choose textures across resource packs and mods; hover preview; only existing supported textures. Color picker RGB/hex/alpha; cancel input.
- [ ] Add/delete/reorder/reset anchors and animations; choose parent/point/anchor, numeric offset and snapping; change layout settings and validate invalid values/cycles.
- [ ] Create/delete widgets, reparent into/out of containers, reset single property/widget/all; Save, Cancel, unsaved dialog and failed validation.
- [ ] Change preview state, exit editor and verify runtime state restored. For HUD, save changes to two different documents, restart and confirm per-HUD overrides persist independently.
- [ ] Create/delete a local HUD or Screen via commands; check no orphan overrides, original pack resources remain intact and deleting while editing is rejected as appropriate.

## Performance (stage 6)

- [ ] Compare a literal Template List with a live bound list; literal rows stay stable and live rows still update immediately. Reorder keyed entries while animating, reload/replace a widget with the same ID and verify custom triggers and watched data use its current context.
- [ ] Toggle nested hidden children repeatedly, including swapping which child is hidden without changing the count; check collapse and reappearance, enabled state propagation and scrollbar behavior on both HUD and Screen.

- [ ] Compare same world, GUI scale, JVM flags and pack before/after refactor using representative HUD and template lists; note frame time, allocation rate, and rebuild spikes. Check F3+T, window resize, changing list entries and extended gameplay.
- [ ] Check latest.log for unexpected layout, factory, rendering or event errors; distinguish deliberate regression fixtures.

Record results here or in an issue. Do not mark manual QA complete until actually tested.

## Recheck after scene feedback

- [ ] Scene 6: in F8 select dependent, expand its anchor constraint; the hidden target is outlined and its attachment point is marked. Hidden widgets are not generally made clickable by this guide.
- [ ] Scene 7: long diagnostics wrap within the scene at small GUI sizes.
- [ ] Scene 8: F8 allows selecting first/second even with a circular layout. Change one Relative to to screen, verify the normal layout is restored; Cancel must restore the original cycle. Do not save edits over the fixture unless intentionally testing persistence.
- [ ] Scene 9: check all combinations of align/verticalAlign in Style, including bound and wrapped text.
- [ ] Scene 12: both counters work independently despite the two intentional factory failures; the labeled error slots stay empty.
- [ ] Scene 13: diagnostics have separate numbered entries, blank spacing and no alternating row fill. In More, expand SOURCE JSON, switch widgets and verify expansion persists; Copy JSON produces valid indented JSON. In Place, toggle the user visibility row; source/condition visibility remains independent. Layout explains when no automatic layout fields apply.

- [ ] Scene 6: select invisible, choose Visible in Place and verify it renders; Hidden hides it; Default restores the authored hidden state. Save/reopen and verify the mode is preserved. Reset removes the override. Test a widget in an inactive state to ensure Visible does not bypass its condition.
- [ ] Style > Text: switch between Literal and Translation. Use `gui.done` for a known translation, a missing key with fallback, and a missing key without fallback. Verify preview, Apply, Save/reopen, and Reset; test a binding on a text widget.
