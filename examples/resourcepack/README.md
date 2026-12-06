# AnchorUI resource pack examples

For Minecraft **1.21.1**, NeoForge or Fabric, with the matching AnchorUI mod installed on the client. No server installation or operator permissions are required for the client commands.

## Install

1. Download the matching branch of the [AnchorUI repository](https://github.com/ludwici/AnchorUI) (Code → Download ZIP) and extract it.
2. Open `examples/resourcepack/` and copy either the entire `AnchorUI-Demos` or `AnchorUI-Starter` folder into the Minecraft profile's `resourcepacks` directory. You can use Options → Resource Packs → Open Pack Folder to find it.
3. Make sure `pack.mcmeta` and `assets/` are directly inside the copied folder, not an extra nested directory.
4. Enable the pack in Options → Resource Packs, then enter a world. Press F3+T after editing any JSON or texture.
5. Use the commands below. Press F8 while in the world for the HUD editor, or while an AnchorUI screen is open for its screen editor. Save/Cancel affects local overrides, not the original JSON.

Disable a pack in the Resource Packs menu to remove its UI resources. You can install both packs, but the starter HUD is always visible while its pack is enabled and may overlap the demo HUDs. Enable one at a time for a clean preview.

## Starter (JSON only)

The starter HUD appears automatically. Try:

| Command | What it demonstrates |
| --- | --- |
| `/anchorui screen open mypack:traveler` | Two-screen dialogue/navigation |
| `/anchorui screen open mypack:bindings` | Player data, bindings and status effects |

The pack contains `hud/status.json` with live health and food bars and the above screens plus `traveler_next.json`.

## Full Demos pack

This pack preserves the original IDs and test commands. Its HUD groups start hidden. Use one group at a time to avoid overlap.

| HUD group | Enable | What to check |
| --- | --- | --- |
| RPG | `/anchorui test rpg on` | Health and hunger bars, shared style |
| Anchors | `/anchorui test hud1 on` | Cross-namespace HUD composition, panel anchors and templates |
| Bindings | `/anchorui test binding on` | Live player values and lists |
| Conditions | `/anchorui test conditions on` | Conditional visibility |
| Vanilla references | `/anchorui test vanilla on` | Anchors relative to vanilla HUD |
| Animations | `/anchorui test animation on` | Animated bars and custom trigger (`/anchorui test pulse`) |

Replace `on` with `off` to hide a group. `/anchorui hud list` shows loaded HUD IDs; F8 or `/anchorui hud edit anchorui:rpg_status` opens the editor (enable the group first).

Open any regular screen with `/anchorui screen open anchorui:<name>`. `/anchorui screen list` lists loaded screen IDs and command completion is available.

| Screen name | Feature |
| --- | --- |
| `bindings` | Data binding and status effects |
| `conditions` | Conditional visibility and enabled state |
| `conditional_content_demo` | Cases, action guards and state |
| `dialogue_intro`, `dialogue_next` | Generic navigation |
| `lifecycle_source_demo`, `lifecycle_target_demo` | Lifecycle, state handoff and return focus |
| `ui_state_demo` | Local UI state |
| `ui_events_demo` | Hover, click, change and lifecycle events |
| `ui_controls_demo`, `ui_controls_textured_demo` | Tabs, checkbox, switch and select |
| `color_picker_demo` | Color and alpha |
| `stage3_compact_demo` | Shared styles and compact controls |
| `visual_demo` | Images, panels, progress, nine-slice |
| `editor_components_demo` | F8 visual editing |
| `multi_anchor_demo` | Multiple anchors |
| `stack_layout_demo`, `advanced_layout_demo` | Row, column, flex, wrap and grid |
| `hidden_space_policy_demo` | Reserve/collapse hidden children |
| `auto_scroll_demo` | Auto size and scrolling |
| `template_list_demo`, `template_grid_demo`, `template_java_demo` | Dynamic rows, grids and Java templates |
| `stage5_animation_demo` | Animation tracks and triggers |

Example: `/anchorui screen open anchorui:advanced_layout_demo`.

### Regression scenes

Use `/anchorui test scene1` through `/anchorui test scene16`. The scene viewer provides previous/next buttons; G toggles layout guides. Scenes 7, 8, 12 and 13 deliberately exercise missing anchors, cyclic anchors, broken/unknown factories and invalid Codec values. Their diagnostics are expected, not installation failures.

See [test scenes](../../docs/TEST_SCENES.md) for the detailed checklist, and [stage 1/2](../../docs/QA_STAGE_1_2.md), [stage 3](../../docs/QA_STAGE_3.md) and [stage 5](../../docs/QA_STAGE_5.md) for in-game QA. `test/anchors.json` is an additional low-level fixture for layout tests, not a regular screen command target.

The full pack includes example assets only. Custom Java widget factories, mutable quest-list test data, event handlers and the pulse animation trigger are registered by the current AnchorUI test infrastructure. This is demonstration data, not an actual quest or dialogue engine.

If a demo is missing, check that AnchorUI-Demos is enabled, that Minecraft is 1.21.1, and reload with F3+T. Check the game log and F8 diagnostics for resource errors. Disable the pack to return to a clean mod installation.
