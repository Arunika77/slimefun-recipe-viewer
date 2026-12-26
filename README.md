<p align="center">
  <img src="src/main/resources/assets/slimefunrecipeviewer/icon.png" width="128" alt="Slimefun Recipe Viewer">
</p>

# Slimefun Recipe Viewer

**Slimefun Recipe Viewer** is a **100% client-side** Fabric mod for **Minecraft 1.21.11 & 26.1–26.4** that brings a JEI-style recipe browser, recursive multi-item craft planner, live crafting HUD, and built-in addon wikis to **Slimefun4** servers — no server-side installation required.

---

## Video Tutorials

| [![All features, keys and wikis](docs/web/video-fitur.webp)](https://youtu.be/N6diDfdWEQs) | [![How to use AutoMake](docs/web/video-automake.webp)](https://youtu.be/o1kScaRpc24) |
| :--- | :--- |
| **[All features, keys and wikis](https://youtu.be/N6diDfdWEQs)** (6:14)<br>Start here if you just installed the mod. | **[How to use AutoMake](https://youtu.be/o1kScaRpc24)** (5:02)<br>From marking your machines to items that craft themselves. |

Both videos are narrated in Indonesian and have English subtitles.

---

## Key Features

### JEI-Style Recipe & Uses Browser
- **Container Sidebar Overlay:** Browse **5,097 items** and **7,997 recipes** across **155 item groups** and **184 recipe types** directly beside any open inventory or container screen.
- **Fast Search & Filtering:** Search by item name, filter by `@group` or `#lore`, switch between addon tabs, and pin frequent items to **Bookmarks** (`A`).
- **Recipe & Uses Lookup:** Press `R` (or left-click) to view an item's 3×3 recipe / machine setup, and `U` (or right-click) to see every recipe that uses it.
- **Resource Pack Texture Integration:** Automatically renders custom Slimefun item textures when using **To Infinity** Slimefun resource packs.
- **Fish textures for Magic Fishing:** a [free add-on pack](https://arunika77.github.io/slimefun-recipe-viewer/pack.html) for To Infinity with 285 fish textures, shared with permission from Racingsky. It is a separate download with its own terms, not part of this mod or its license.
- **Slimefun Resourcepack by xMikux** (from v1.30.0): also supports [this pack](https://github.com/xMikux/Slimefun-Resourcepack) for 1,289 items. Download it from its author; it is not included here. Minecraft 26.x normally refuses its v1.9.0 release, and this mod makes it load without changing the file (choose **Yes** if the game says it was made for an older version). Items without a texture in the pack keep their normal look. Items in your inventory and in chests only use this pack if the server has installed its `item-models.yml`.
- **Customizable Themes:** Native **Minecraft UI** container styling by default with a gear **Settings** button, alongside **Neo Brutalism Light** and **Neo Brutalism Dark** themes and optional transparent overlay mode.
- **Clean Inventory Effects:** Active potion effects automatically shrink into compact icons inside the inventory gap with hover tooltips and optional background hiding so they never collide with the item grid.

### Multi-Item Batch Craft Planner, Multi-Tracked Colored Chests & Live HUD
- **Full Recursive Breakdown & Alternative Recipes:** Press `P` on any item to break down every intermediate step down to base raw materials, switch between alternative recipes (`1/2`, click pill or open recipe picker), and combine shared ingredients across targets.
- **Vanilla items from Slimefun machines** (from v1.32.0): the **Vanilla** tab lists the 484 vanilla items that Slimefun machines can make (gravel, sand, dyes and more). In the planner, vanilla ingredients stay raw materials until you click their `+N` button and pick a machine. Turn it off with **Plan Vanilla** in the settings. AutoMake collects vanilla items instead of making them, except the tools and armor described under AutoMake.
- **Multi-Item Queue & Stack Formatting:** Plan multiple target items simultaneously with readable stack counts (e.g., `90 (1st+26)`). A target is the total you want to own, so items you already have count towards it.
- **Progression Tree:** Mark items you already auto-produce as automated so the planner skips their sub-recipes automatically.
- **Multi-Tracked Colored Chests (`16 Dye Colors`):** Link multiple Chests, Double Chests, Barrels, Ender Chests, and Shulker Boxes (`K` or `+ Track This Chest`), paint any tracked container with **16 Minecraft dye colors** in-world (with Better Block Entities / Sodium / Iris compatibility), and see compact colored swatch boxes directly in step tooltips instead of coordinate clutter.
- **In-Game HUD Overlay:** Keep your current crafting checklist (`H`) and active Industrial Miner Next-Center status bar visible while playing (`V` to open Planner).
- **Recipe Card on the HUD** (from v1.35.0): see the machine, the 3x3 or 6x6 grid and how much you have and need without opening a menu, for the current planner step or for one recipe you **Pin**, no planner needed.

### Industrial Miner Area Marker (`11×11` / `7×7`) & Next-Center Advisor
- **Auto-Detection & Completion:** Automatically records the `11×11` footprint when right-clicking an **Advanced Industrial Miner** (`7×7` for standard **Industrial Miner**) multiblock (`Blast Furnace + Chest + 2 upward Pistons + Diamond/Iron Blocks`) and switches status to **Done** upon Slimefun's completion chat message.
- **Toggleable 3D Grid & Smart Next Center:** Toggle in-world 3D area boxes (right-click **Miner** in the planner), manually mark or remove zones (`N` / `Shift+N` Manager), and follow the emerald **Next Center** beacon (`stride = 11`) that guides exact zero-overlap, zero-gap placement.

### AutoMake with Fast Machines (press `V`, then the AutoMake tab; before v1.36.0: press `J`)
*Available from v1.26.0 on Minecraft 26.2 and 26.3, and from v1.36.1 on Minecraft 1.21.11.*

- Open a Fast Machine or Fluffy Barrel and click **+ Mark for AutoMake** below its menu. Tracked chests are used as sources too, and any of them can be turned into a buffer for finished items: open the tracked chest and click **AutoMake Buffer** below its menu.
- **Network Grid** (from v1.28.0): mark one Network Grid or Advanced Grid and AutoMake takes every material from your network there, so you do not need to mark each storage. If a search filter is set on the grid, clear it first.
- **Network stock in the planner** (from v1.29.0): the Craft Planner also counts what is in the marked Network Grid and Fluffy Barrels, as of the last time you opened them. Open the grid once (every page) to refresh it.
- **Networks workbenches** (from v1.33.0): Fast Quantum Workbench, Fast Expansion Workbench and, from v1.34.0, Fast Storage Upgrade Table are supported. Quantum Storages, Cells and Cargo Storage Units that still hold items are never counted or used as materials, because the machines only accept empty ones.
- **Mob Data Cards** (from v1.43.0): AutoMake supports the Fast Mob Data Infuser. All filled cards share one server ID and the name "Mob Data Card", so the mod reads the mob stored on the card. That also makes the card's texture from your resource pack show on the real item.
- **Tools and armor from a Fast Crafting Table** (from v1.38.0): items such as Diamond Hoes do not stack, so collecting a thousand of them is not practical. Click `+1` next to the tool under Raw Materials and AutoMake crafts it from Diamonds and Sticks in a marked **Fast Crafting Table**, a few at a time, and uses them right away. This covers 32 vanilla tools, weapons and armor pieces. Tools that are worn or enchanted are never used as materials. The Bedrock version of the table and the Fast Furnace are not supported.
- **Check before you start** (from v1.29.0): the **AutoMake** tab shows whether all materials are available and about how many buffer slots the plan needs at its peak, compared with the free slots you have.
- Set a target in the Craft Planner, open its **AutoMake** tab and choose **Start**. AutoMake takes the materials, loads each machine, picks the recipe and crafts up to 512 at a time.
- **Walk** lets it walk, jump and drop to marked blocks up to 64 blocks away. It never breaks or places blocks and cannot open closed doors. Turn it off to stay in place.
- It checks materials and machines before using anything, waits when a machine is out of energy, and crafts only what is still missing from the target amount. Press `V` or close a menu to stop.
- **Continue** (from v1.29.0): after a stop, press **Continue** to carry on from what is already made. Storage read in the last 2 hours is not opened again unless a material turns out to be missing.
- With a buffer chest turned on, crafted items and leftover materials are stored between rounds so the next round stays large. The last round stays in your inventory, and materials AutoMake took but did not use go back to the buffer chest at the end. When every buffer chest is full, AutoMake stops and tells you, instead of crafting one item at a time. Keep at least one inventory slot empty: AutoMake opens blocks with an empty hand because some Slimefun items block the click.
- **Inventory Profiles Next** (from v1.34.1): its Locked Slots no longer block AutoMake from taking or storing items in chest slots that share a number with a locked slot.
- **Action** and **Item** set the delays and can be raised for busy servers. Left-click for the next value, right-click for the previous one.

### See What Is Inside a Machine without Opening It (from v1.40.0)
- **Labels on the block:** open a Magic Fish Refinery, Magic Aquarium, Propagation or Garden Cloche once (compressed versions too) and its fish or plants stay visible on the machine. Red means empty, yellow means something is missing, such as a second fish, Genetic Nectar or room in the output. Look at a machine for the full contents, what a Propagation pair can make, and when you last opened it.
- **What the labels cannot know:** the server only sends the contents while the menu is open, so a label shows what you saw last. If someone else changes the machine, open it again.
- **New machines and the Input Configurator** (from v1.42.0): a machine you just placed is labeled Empty right away, and pasting with SlimeFrame's Input Configurator updates the label from the server's chat messages, without opening the machine.
- **Find machines** (`Shift + J`): search for a fish, a plant, `empty` or `output full`, then click a row to highlight those machines in the world.
- **Scan:** **Scan new** walks along the machines around you and opens each one that has no label yet; **Rescan all** opens every one again. It only opens and closes menus and never moves items. Keep one hotbar slot empty and press `J` to stop. These are automated clicks, so check that your server allows them.

### Built-In Addon Wikis
- **English and Indonesian** (from v1.42.0): the wikis follow your Minecraft language, and a button in the top right corner switches it. Item, effect and mode names stay in English to match the server.
- **Slimefun for beginners** (from v1.46.0): what Slimefun is, what to do first, how to build and use the 13 basic machines, and what the error messages mean. 15 Ponder scenes show each machine being built block by block. Hold **W** on a basic machine, press the Wiki button on its recipe page, or open it from the settings.
- **Energy and Cargo** (from v1.47.0): two wiki pages and 7 Ponder scenes that make the invisible connections visible. They draw the lines between the parts and count the blocks: at most 6 blocks in between for energy, 5 for cargo. Hold **W** on an Energy Regulator, a connector, a capacitor or a Cargo Node to open them.
- **Ponder scenes for Networks** (from v1.45.0): 11 short 3D animations that show, step by step, how a network works: storage, transfers, power and automatic crafting. Hold **W** on a Networks item, or open the Ponder tab in the Networks Wiki.
- **Genetic Chickengineering:** Mendelian chicken gene combinations and breeding reference.
- **Cultivation:** Crop breeding, cross-pollination, and propagation reference.
- **SlimeTinker:** Tool and armor material trait browser and part combiner reference.
- **Networks** (from v1.39.0): what each of the 315 Networks items does, what every transfer mode means, and autocrafting step by step, including the Machine Assembly Drive.

### Recipes from the Server's Slimefun Guide (from v1.39.0)
- When a server adds items this mod does not know yet, open the recipe in the Slimefun Guide and it is saved for the Recipe Viewer, the planner and AutoMake. Recipes with ingredients you have not researched cannot be saved.
- Networks pages hide the item IDs. Click **Not saved yet. Click here to save** above the menu and the mod opens the same item with `/sf search`.
- Manage saved recipes under **Guide Recipes** in the settings: turn reading off, delete them, or **Export** them to a file that contains only recipes.

---

## Screenshots & Feature Walkthrough

### 1. JEI-Style Container Overlay, Search & Recipe Viewer

#### Transparent Item Browser beside Inventory
Displays all Slimefun4 and addon items directly beside any open inventory or container screen, complete with addon filter tabs, pagination (`1/6`), a search box at the bottom-right, and native To Infinity resource pack textures.

![Container Sidebar Overlay](docs/screenshots/01-overlay-browser.png)

#### Real-Time Search & Action Tooltips
Typing in the bottom-right search bar (e.g. `Rein`) filters matching items immediately; hovering over any item reveals its Slimefun ID, category group, and quick-key shortcuts (`[R]` Recipes, `[U]` Uses, `[A]` Bookmark, `[P]` Plan).

![Search & Tooltip](docs/screenshots/02-search-tooltip.png)

#### Recipes Viewer (3×3 / Machine Lookup)
Pressing `R` (or left-clicking) opens the crafting recipe grouped by machine tabs at the top (such as `Smeltery`), clearly rendering shaped or shapeless 3×3 inputs, output quantity, and Clean Neo Brutalism Light styling.

![Recipes Viewer](docs/screenshots/03-recipes-viewer.png)

#### Uses Viewer (Ingredient Reverse Lookup)
Pressing `U` (or right-clicking) displays every recipe where the selected item is consumed as an ingredient across pages (e.g., `1/38` for Reinforced Alloy Ingot in `Enhanced Crafting Table`).

![Uses Viewer](docs/screenshots/04-uses-viewer.png)

---

### 2. Multi-Item Batch Craft Planner & Live HUD

#### Recursive Batch Craft Planner
Pressing `P` on an item (such as `Reinforced Alloy Ingot x64`) breaks down every intermediate step recursively all the way down to base raw materials (`Coal`, dusts, ingots), consolidating shared sub-crafts with stack counts (`(1st)`, `(2st)`, `(8st)`), a **Progress** tab, an **AutoMake** tab, and live Tracked Chest (`Chests: 12`) integration. The planner sits on the left so the item browser keeps its full width.

![Craft Planner](docs/screenshots/05-craft-planner.png)

#### Step Breakdown Tooltip with Inventory & Tracked Chest Math
Hovering any craft step shows the exact target machine, total needed quantity, available stock inside your player inventory and synced Tracked Chest (`364 (5st+44)`), and how many items remain to craft — completed steps automatically sink below active ones.

![Craft Planner Row Tooltip](docs/screenshots/06-planner-chest-tooltip.png)

#### In-World Planner HUD Overlay
Toggle the transparent HUD overlay with `H` to track `Next Craft Steps` and `Missing Raw` materials in real time while mining or walking around your base (`[V] Planner`, `[H] Hide HUD`).

![In-World Planner HUD](docs/screenshots/07-planner-hud.png)

#### Recipe Card on the HUD (from v1.35.0)
See the recipe itself without opening the planner. The card shows the machine, the 3x3 (or 6x6) grid, and `have/need` for every ingredient of the whole step, counting your inventory and tracked storage: green is enough, yellow is short.

- **Current planner step:** set the HUD view to `HUD:Recipe` in the planner or the settings. The first step you can craft is shown and the card moves on when it is done. `→` shows the next step and `Shift + →` the previous one.
- **One pinned recipe, no planner needed:** open any recipe, set the amount with `-` / `+` (`Shift` for steps of 64), and click **Pin**. The card stays after a restart until you click **Unpin** there or **HUD:Unpin** in the planner.

![Recipe Card on the HUD](docs/screenshots/29-recipe-hud.png)

---

### 3. Tracked Chest Sync

#### Linking & Syncing a Storage Chest
Aim at a chest and press `K` (or click **Track This Chest** inside its container UI) to link it to the planner; whenever you open that chest, its live contents synchronize automatically (`Tracked Chest: 1254 items`).

![Tracked Chest Synced](docs/screenshots/08-tracked-chest-synced.png)

#### Tracked Chest Status Tooltip
Hovering over the Tracked Chest pill displays its saved coordinates (`Double Chest (-1994, 62, 8005)`), last sync time, distinct item types, and total synced item count.

![Tracked Chest Tooltip](docs/screenshots/09-tracked-chest-tooltip.png)

#### Pausing Tracked Chest Subtraction
Click the Tracked Chest button to toggle between active subtraction and `Tracked Chest: PAUSED` whenever you want the Craft Planner to count only your player inventory without untracking the chest's location.

![Tracked Chest Paused](docs/screenshots/10-tracked-chest-paused.png)

#### Removing a Tracked Chest
Click the `x` button next to the Tracked Chest indicator (`Stop tracking this chest`) to clear the linked chest snapshot anytime.

![Stop Tracking Chest](docs/screenshots/11-tracked-chest-untrack.png)

---

### 4. Genetic Chickengineering (GCE) Wiki

#### Guide
Explains what the genes mean (`bb` on, `Bb` hidden, `BB` off), the six basic genes, how to breed from a wild chicken up to Tier 6 step by step, and how fast each chamber works.

![GCE Wiki Guide](docs/screenshots/12-gce-wiki-guide.png)

#### Chickens
Pick any of the 64 chickens to see what it makes, its genes, its speed and **How to get it**: every pair you can breed, and the chance to get a pure chick. Click a pair to open it in the Breeding tab.

![GCE Chickens](docs/screenshots/13-gce-wiki-tree.png)

#### Breeding
Choose two parents, click a gene to change it, and see every possible chick with its chance. **Breed the chicks** moves on to the next generation.

![GCE Breeding Calculator](docs/screenshots/14-gce-wiki-punnett.png)

---

### 5. Cultivation Wiki

#### Guide
Shows where to find the 7 starter plants, how to breed with Crop Sticks or machines, and what Level, Speed and Strength do.

![Cultivation Wiki Guide](docs/screenshots/15-cultivation-wiki-guide.png)

#### Plants
Pick any of the 89 plants to see what it gives, its parents (for example `Lapis + Wealth` for `Diamond`), every breeding step from the starter plants, and what you can breed with it.

![Cultivation Plants](docs/screenshots/16-cultivation-wiki-tree.png)

#### Breeding
Choose two parents, set their stats with `-` and `+`, and compare the chances for Crop Sticks and the Propagation machine.

![Cultivation Breeding Calculator](docs/screenshots/17-cultivation-wiki-breeder.png)

---

### 6. SlimeTinker Wiki

The **Guide** tab explains how to build Tinker's gear step by step and what each part costs.

#### Builder
Pick a part, pick the effect you want, and see what your tool or armor will do and how to get each material. **Send materials to Planner** adds them to the Craft Planner.

![SlimeTinker Builder](docs/screenshots/18-slimetinker-builder.png)

#### Effects
Search all 145 effects by what they do (`smelt`, `3x3`, `haste`, `heal`, `exp`) or by part, then press **Use in Builder**.

![SlimeTinker Effects](docs/screenshots/19-slimetinker-effects.png)

#### Materials
See how to get each of the 57 materials and what it does in every part. The **Modifiers** button lists all modifiers and their cost.

![SlimeTinker Materials](docs/screenshots/20-slimetinker-materials.png)

---

### 7. Native Minecraft UI, Alternative Recipes & Multi-Tracked Colored Chests

#### Native Minecraft UI Planner with Alternative Recipes & Color Swatches
Features native 9-sliced **Minecraft UI** styling, clickable alternative recipe pills (`1/2`, `2/4`), multi-chest inventory tracking (`Chests:4`), Industrial Miner shortcut (`Mine:2`), and compact inline **colored chest swatches** directly inside step ingredient tooltips (`Quartz Block`) so you immediately know which color chest stores each material.

![Multi Planner Minecraft UI and Colored Tooltip Swatch](docs/screenshots/21-planner-colored-swatch-tooltip.jpg)

#### 16-Color Chest Palette Picker
Open any tracked Chest, Double Chest, Barrel, Ender Chest, or Shulker Box to pick from **16 Minecraft dye presets** (`White` to `Pink` plus `Clear Color`) from the bottom bar (`Right-Click` quick-cycles colors, `Info:N` opens the Tracked Chests Manager).

![16-Color Chest Palette Picker](docs/screenshots/22-colored-chest-palette-picker.jpg)

#### Real In-World Colored Containers
Tracked containers dynamically change color in 3D space with animated lids, shadows, and clean compatibility with Vanilla, Sodium, Iris shaders, and Better Block Entities (`BBE`).

![In-World Colored Chests and Shulker Boxes](docs/screenshots/23-colored-chests-in-world.jpg)

---

### 8. Industrial Miner Area Marker (`11×11`) & Next-Center Advisor

#### Mined Territory Boxes & Suggested Next Center Beacon
Tracks completed (`Coral-Red`) and currently mining (`Cyan`) `11×11` Advanced Industrial Miner (or `7×7` Industrial Miner) zones in 3D, auto-updates on Slimefun's completion message, and highlights the optimal edge-to-edge **Next Center** (`Next 11x11: X, Y, Z`) with an emerald beacon pillar and HUD strip for zero-gap, zero-overlap mining.

![Industrial Miner 11x11 Overlay and Next Center](docs/screenshots/24-industrial-miner-area-overlay.jpg)

---

### 9. AutoMake with Fast Machines (Minecraft 26.2, 26.3, and 1.21.11)

#### Step 1: Place Your Machines and Storage
Put Fast Machines, Fluffy Barrels and chests close together and give the machines power. In this example, two Fluffy Barrels hold the dusts and the vanilla barrel on the left is the buffer for finished items.

![AutoMake Setup with Fast Machines and Fluffy Barrels](docs/screenshots/25-automake-setup.png)

#### Step 2: Mark Each Machine and Fluffy Barrel
Open the block and click **+ Mark for AutoMake** below its menu. Click the button again to unmark it. Normal chests and barrels only need to be tracked with `K`.

![Mark for AutoMake Button](docs/screenshots/26-automake-mark-button.png)

#### Step 3: Check the List and Press Start
Press `V`, choose an item as the target, then open the **AutoMake** tab. It lists every marked block and whether it is `In reach`, can be reached on foot (`Walk`) or is too far (`Far`). Set **Buffer: ON** for the chests that may receive finished items, then choose **Start**.

![AutoMake Tab in the Craft Planner](docs/screenshots/27-automake-screen.png)

#### Step 4: Let It Craft
AutoMake collects the materials, loads the machine, picks the recipe and crafts every step of the plan. The text above the menu shows what it is doing. Press `V` to stop at any time: the planner opens on the AutoMake tab, where **Continue** picks up from what is already made. Closing the menu with `Esc` also stops it.

![AutoMake Crafting Bronze Ingots](docs/screenshots/28-automake-crafting.png)

> Some servers do not allow automation. Check the server rules before using AutoMake.

---

## Supported Slimefun Ecosystems (19)

- **Slimefun4** (Core)
- **Supreme 2.0**
- **Magic Fishing**
- **InfinityExpansion 2**
- **Networks Expansion**
- **Simple Material Generators (SMG)**
- **Genetic Chickengineering**
- **FoxyMachines**
- **FluffyMachines**
- **DynaTech**
- **Cultivation**
- **Bump**
- **SlimeTinker**
- **FastMachines**
- **FN Amplifications**
- **SlimeFrame**
- **Flower Power**
- **Extra Tools**
- **ExtraGear**

*(Note: Several addon recipe sets and extended/compressed items in this database are synced with the Hama Universe server's addon lineup; other servers may vary slightly depending on their plugin configuration.)*

---

## Default Keybinds

| Action | Default Key |
| :--- | :--- |
| Open Craft Planner; stop AutoMake while it runs | `V` |
| Toggle Planner HUD | `H` |
| HUD Recipe Card: Next / Previous Step | `→` / `Shift + →` |
| Track Aimed Chest / Chest List | `K` / `Shift + K` |
| Mark Miner Area / Miner Area Manager | `N` / `Shift + N` |
| Machine Labels On/Off, or stop a machine scan / Machine List | `J` / `Shift + J` |
| *In menus, on the item under the cursor:* Show Recipes | `R` |
| *In menus:* Show Uses | `U` |
| *In menus:* Bookmark Item | `A` |
| *In menus:* Plan Item (`Shift` = add to the current plan) | `P` or `V` |
| *In menus:* Show / Hide the Item Browser (fixed) | `Ctrl + O` |
| *In the planner:* Close | `V`, `Esc` or `E` (your inventory key) |

All keybinds can be customized in **Options → Controls**, and visual/planner settings are accessible via **Mod Menu**.

---

## Featured Server — Hama Universe (Season 2)

Looking for an active Slimefun4 server where all 19 addons and extended recipes in this mod work right out of the box? Try **Hama Universe**!

- **Cave Realm:** Build your Slimefun progression, gather resources, and automate machines & endgame technology.
- **Anarchy Realm:** High-risk, high-reward Overworld exploration with PvP, griefing, and balance farming.
- **Cross-Realm Play:** Move freely between realms, transfer gear & resources with `/storage`, and open the server menu with `/hama`.

| Edition | Server Address |
| :--- | :--- |
| **Java** | `hamauniverse.my.id` |
| **Bedrock** | `hamauniverse.my.id` (Port: `12022`) |

---

## Credits

Thanks to **Mybezo**, who works on the Slimefun and addon versions this mod's data is based on, and to all of the original Slimefun and addon authors. This mod is a separate, client-side project and is not affiliated with them. It does not include their plugins.

---

## Requirements & Building from Source

- **Minecraft:**
  - `26.2` and `26.3` (`main`, Java 25+)
  - `1.21.11` (`main`, Java 21+ to play, JDK 25 to build)
  - `26.1` / `26.1.1` / `26.1.2` (branch `mc/26.1`, Java 25+)
  - `26.4` / `26.4.x` (branch `mc/26.4`, Java 25+)
- **Mod Loader:** Fabric Loader (`>= 0.20.1` for `26.2`–`26.4`, `>= 0.18.4` for `26.1.x`, `>= 0.17.3` for `1.21.11`)
- **Required Dependency:** Fabric API
- **Optional Dependency:** Mod Menu

Build and run unit tests:

```bash
# Minecraft 26.2 (default)
./gradlew test build

# Minecraft 26.3
./gradlew -Pmc=26.3 test build

# Minecraft 1.21.11 (jar in build/mc1.21.11/libs)
./gradlew -Pmc=1.21.11 test build
```

---

## License

Licensed under the [MIT License](LICENSE).
