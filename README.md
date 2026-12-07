<h1>AnchorUI</h1>

<p><strong>Build interfaces, not rendering code.</strong></p>

<p>AnchorUI is a data-driven UI framework for Minecraft that simplifies the creation of custom screens and HUDs. Instead of manually implementing rendering, positioning, and interaction logic in Java, developers can define their interfaces using JSON and extend their functionality through the Java API.</p>

<p>Whether you are creating an RPG HUD, a character menu, a quest interface, or an entirely custom user interface, AnchorUI provides the tools to bring your ideas to life.</p>

<h2>Key Features</h2>

<ul><li><strong>Anchor-based positioning</strong> — attach widgets to screen edges, other widgets, or vanilla HUD elements.</li><li><strong>Visual editor</strong> — create, customize, and reposition widgets directly in-game.</li><li><strong>Data bindings</strong> — display dynamic Minecraft values or custom data provided by other mods.</li><li><strong>Conditions and states</strong> — create reactive interfaces that respond to gameplay.</li><li><strong>Animations</strong> — customizable transitions, easing functions, delays, and custom triggers.</li><li><strong>Layouts and containers</strong> — rows, columns, grids, and scrollable containers.</li><li><strong>Reusable styles and templates</strong> — build consistent interfaces with less repetition.</li><li><strong>Localization</strong> — support for Minecraft translation keys and fallback text.</li><li><strong>Extensible Java API</strong> — register custom widgets, data sources, actions, formatters, conditions, and animation triggers.</li></ul>

<h2>Why AnchorUI?</h2>

<p>Traditional Minecraft interface development often requires repetitive rendering and layout code. Even small visual changes can require modifying Java classes and rebuilding the mod.</p>

<p>AnchorUI separates interface design from application logic.</p>

<p>Developers can focus on functionality, while designers and modpack creators can customize interfaces through resource packs without recompiling the mod.</p>

<p>The shared anchor-based layout system even allows widgets from different mods to be positioned relative to each other.</p>

<h2>Example: RPG HUD</h2>

<p>What does it take to create a custom health and hunger HUD with live data and smooth progress bar transitions?</p>

<p>Just one HUD definition and a reusable style.</p>

<p><code>assets/mymod/anchorui/hud/status.json</code></p>

<pre>{&#10;  &quot;style&quot;: &quot;anchorui:style/rpg_progress&quot;,&#10;  &quot;entities&quot;: [&#10;    {&#10;      &quot;type&quot;: &quot;anchorui:progress&quot;,&#10;      &quot;id&quot;: &quot;mymod:health&quot;,&#10;      &quot;position&quot;: {&#10;        &quot;point&quot;: &quot;BOTTOMLEFT&quot;,&#10;        &quot;x&quot;: 18,&#10;        &quot;y&quot;: -45&#10;      },&#10;      &quot;size&quot;: {&#10;        &quot;width&quot;: 180,&#10;        &quot;height&quot;: 16&#10;      },&#10;      &quot;value&quot;: {&#10;        &quot;bind&quot;: &quot;anchorui:player.health&quot;&#10;      },&#10;      &quot;max&quot;: {&#10;        &quot;bind&quot;: &quot;anchorui:player.max_health&quot;&#10;      },&#10;      &quot;fillColor&quot;: &quot;#D95565&quot;,&#10;      &quot;showText&quot;: true,&#10;      &quot;sizeTransition&quot;: {&#10;        &quot;duration&quot;: 420,&#10;        &quot;easing&quot;: &quot;easeOut&quot;&#10;      }&#10;    },&#10;    {&#10;      &quot;type&quot;: &quot;anchorui:progress&quot;,&#10;      &quot;id&quot;: &quot;mymod:food&quot;,&#10;      &quot;position&quot;: {&#10;        &quot;point&quot;: &quot;TOPLEFT&quot;,&#10;        &quot;anchor&quot;: &quot;BOTTOMLEFT&quot;,&#10;        &quot;relativeTo&quot;: &quot;mymod:health&quot;,&#10;        &quot;y&quot;: 3&#10;      },&#10;      &quot;size&quot;: {&#10;        &quot;width&quot;: 180,&#10;        &quot;height&quot;: 16&#10;      },&#10;      &quot;value&quot;: {&#10;        &quot;bind&quot;: &quot;anchorui:player.food&quot;&#10;      },&#10;      &quot;max&quot;: 20,&#10;      &quot;fillColor&quot;: &quot;#D59D4A&quot;,&#10;      &quot;showText&quot;: true,&#10;      &quot;sizeTransition&quot;: {&#10;        &quot;duration&quot;: 420,&#10;        &quot;easing&quot;: &quot;easeOut&quot;&#10;      }&#10;    }&#10;  ]&#10;}</pre>

<p>Define the shared style at <code>assets/anchorui/anchorui/style/rpg_progress.json</code>:</p>

<pre>{&#10;  &quot;anchorui:progress&quot;: {&#10;    &quot;padding&quot;: {&#10;      &quot;left&quot;: 1,&#10;      &quot;right&quot;: 1,&#10;      &quot;top&quot;: 1,&#10;      &quot;bottom&quot;: 1&#10;    },&#10;    &quot;background&quot;: {&#10;      &quot;color&quot;: &quot;#AA231E27&quot;&#10;    },&#10;    &quot;borderColor&quot;: &quot;#FFB8AAB7&quot;,&#10;    &quot;borderWidth&quot;: 1&#10;  }&#10;}</pre>

<p>Both bars automatically respond to changes in player statistics, smoothly animate their fill, and remain anchored together across different resolutions and GUI scales.</p>

<p><strong>No custom Java rendering code required.</strong></p>

<h2>In-Game Visual Editor</h2>

<p>Press <strong>F8</strong> to edit AnchorUI interfaces directly in Minecraft.</p>

<p>Adjust positions, anchors, layouts, textures, colors, text, visibility, and animations with an immediate visual preview. Inspect the original JSON or copy the current widget configuration into your resource pack.</p>

<h2>Who Is It For?</h2>

<ul><li><strong>Mod developers</strong> building custom interfaces.</li><li><strong>Modpack creators</strong> looking for greater control over their packs.</li><li><strong>UI designers</strong> working with resource packs instead of rendering code.</li><li><strong>Players</strong> who want to personalize AnchorUI-powered interfaces.</li></ul>

<p>AnchorUI is a client-side framework rather than a standalone gameplay mod.</p>

<h2>Documentation &amp; Examples</h2>

<ul><li><a href="https://github.com/ludwici/AnchorUI">GitHub Repository</a></li><li><a href="https://github.com/ludwici/AnchorUI/blob/1.21.1/docs/INTEGRATION_GUIDE.md">Integration Guide</a></li><li><a href="https://github.com/ludwici/AnchorUI/blob/1.21.1/docs/JAVA_EXTENSION_API.md">Java Extension API</a></li><li><a href="https://github.com/ludwici/AnchorUI/tree/1.21.1/examples/resourcepack">Example Resource Packs</a></li></ul>

<p><strong>Less boilerplate. More creativity.</strong></p>

<p>My modpacks:<br><a href="https://www.curseforge.com/minecraft/modpacks/cobblewatch"><img src="https://i.postimg.cc/kg0VTRKw/Untitled-125.jpg" alt="cobblewatch"></a></p>

<p>Check my other mods:</p>

<p><a href="https://www.curseforge.com/minecraft/mc-mods/carpet-variants"><img src="https://i.imgur.com/G1XpmL4.png" alt="carpet-variants"></a> <a href="https://www.curseforge.com/minecraft/mc-mods/copper-deco"><img src="https://i.postimg.cc/8c2kJqYK/copperdeco125.png" alt="copper-deco"></a> <a href="https://www.curseforge.com/minecraft/mc-mods/mob-loot-variants"><img src="https://i.imgur.com/n1X16BM.png" alt="mob-loot-variants"></a> <a href="https://www.curseforge.com/minecraft/mc-mods/better-block-sounds-fork"><img src="https://i.imgur.com/epM9STT.png" alt="better-block-sounds-fork"></a> <a href="https://www.curseforge.com/minecraft/mc-mods/slime-overhaul"><img src="https://i.postimg.cc/7LPXcWkr/so-logo-mini.png" alt="slime-overhaul"></a> <a href="https://www.curseforge.com/minecraft/mc-mods/polyglot"><img src="https://i.postimg.cc/d3RCh0RZ/polyglot-mini.jpg" alt="polyglot"></a> <a href="https://www.curseforge.com/hytale/mods/weapon-mastery"><img src="https://i.postimg.cc/C1fM4HHC/WM125.jpg" alt="weapon-mastery"></a> <a href="https://www.curseforge.com/minecraft/mc-mods/big-water"><img src="https://i.postimg.cc/NMB0gG5S/icon.png" alt="bigwater"></a> <a href="https://www.curseforge.com/minecraft/mc-mods/tooltipfix-modern"><img src="https://i.postimg.cc/6qSwj7h9/637375641204961499.jpg" alt="tooltipfixmodern"></a> <a href="https://www.curseforge.com/minecraft/mc-mods/geotagged-screenshots-modern"><img src="https://i.postimg.cc/Hk1LqTBC/638380104633127064-125.png" alt="geotagged-screenshots-modern"></a> <a href="https://www.curseforge.com/minecraft/mc-mods/ad-astra-emi-compat"><img src="https://i.postimg.cc/RFhC7hVf/Ad-Astra-EMI-Compat-logo-125.png" alt="ad-astra-emi-compat"></a> <a href="https://www.curseforge.com/minecraft/mc-mods/cobblemon-raid-den-icons"><img src="https://i.postimg.cc/fywpGqft/cri.png" alt="cobblemon-raid-den-icons"></a> <a href="https://www.curseforge.com/minecraft/mc-mods/cobblemon-pokedex-network"><img src="https://i.postimg.cc/pLhfzVGZ/cpn.png" alt="cobblemon-pokedex-network"></a> <a href="https://www.curseforge.com/minecraft/mc-mods/cobblemon-streamer-mode"><img src="https://i.postimg.cc/8zX55R0Q/csm.png" alt="cobblemon-streamer-mode"></a></p>
