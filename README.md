<p align="center">
  <img src="src/main/resources/assets/slimefunrecipeviewer/icon.png" width="128" alt="Slimefun Recipe Viewer">
</p>

# Slimefun Recipe Viewer

**Slimefun Recipe Viewer** is a **100% client-side** Fabric mod for **Minecraft 1.21.11 & 26.1–26.4** that brings a JEI-style recipe browser, recursive multi-item craft planner, live crafting HUD, and built-in addon wikis to **Slimefun4** servers — no server-side installation required.

---

## Key Features

### JEI-Style Recipe & Uses Browser
- **Container Sidebar Overlay:** Browse **5,094 items** and **7,994 recipes** across **155 item groups** and **184 recipe types** directly beside any open inventory or container screen.
- **Fast Search & Filtering:** Search by item name, filter by `@group` or `#lore`, switch between addon tabs, and pin frequent items to **Bookmarks** (`A`).
- **Recipe & Uses Lookup:** Press `R` (or left-click) to view an item's 3×3 recipe / machine setup, and `U` (or right-click) to see every recipe that uses it.
- **Resource Pack Texture Integration:** Automatically renders custom Slimefun item textures when using **To Infinity** Slimefun resource packs.
- **Customizable Themes:** Transparent overlay with readable **Neo Brutalism Dark**, **Neo Brutalism Light**, and **Classic** UI themes.
- **Clean Inventory Effects:** Active potion effects automatically shrink into compact icons inside the inventory gap with hover tooltips and optional background hiding so they never collide with the item grid.

### Multi-Item Batch Craft Planner & Live HUD
- **Full Recursive Breakdown:** Press `P` on any item to break down every intermediate step down to base raw materials, combining shared ingredients across targets for efficient batch crafting.
- **Multi-Item Queue & Stack Formatting:** Plan multiple target items simultaneously with readable stack counts (e.g., `90 (1st+26)`).
- **Progression Tree:** Mark items you already auto-produce as automated so the planner skips their sub-recipes automatically.
- **Inventory & Chest Tracking:** Auto-check ingredients in your inventory, optionally link a target chest (`K`) to include its cached contents whenever opened, or switch to manual checklists. Completed steps move out of the way so your next craft step stays on top.
- **In-Game HUD Overlay:** Keep your current crafting checklist visible while playing (`H` to toggle HUD, `V` to open the Planner menu).

### Built-In Addon Wikis
- **Genetic Chickengineering:** Mendelian chicken gene combinations and breeding reference.
- **Cultivation:** Crop breeding, cross-pollination, and propagation reference.
- **SlimeTinker:** Tool and armor material trait browser and part combiner reference.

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
Pressing `P` on an item (such as `Reinforced Alloy Ingot x64`) breaks down every intermediate step recursively all the way down to base raw materials (`Coal`, dusts, ingots), consolidating shared sub-crafts with stack counts (`(1st)`, `(2st)`, `(8st)`), Progression (`Prog`), and live Tracked Chest (`Chest: 12`) integration.

![Craft Planner](docs/screenshots/05-craft-planner.png)

#### Step Breakdown Tooltip with Inventory & Tracked Chest Math
Hovering any craft step shows the exact target machine, total needed quantity, available stock inside your player inventory and synced Tracked Chest (`364 (5st+44)`), and how many items remain to craft — completed steps automatically sink below active ones.

![Craft Planner Row Tooltip](docs/screenshots/06-planner-chest-tooltip.png)

#### In-World Planner HUD Overlay
Toggle the transparent HUD overlay with `H` to track `Next Craft Steps` and `Missing Raw` materials in real time while mining or walking around your base (`[V] Planner`, `[H] Hide HUD`).

![In-World Planner HUD](docs/screenshots/07-planner-hud.png)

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

#### Mendelian Genetics Guide Tab
Explains the 6 base recessive alleles (`b`, `c`, `d`, `f`, `s`, `w`), homozygous vs carrier genotypes (`BB` / `Bb` / `bb`), mutation mechanics, and tier-by-tier breeding workflow.

![GCE Genetics Guide](docs/screenshots/12-gce-wiki-guide.png)

#### Chicken Family Tree (`Tree (64)`)
Inspect any resource chicken across Tiers `T0–T6` (such as `Netherite Chicken`), complete with its target DNA string (`bbccddffssww`), production speed, optimal parent pairings, F1/F2 odds, and one-click `Set P1` / `Set P2` actions.

![GCE Genetics Tree](docs/screenshots/13-gce-wiki-tree.png)

#### Interactive Punnett Square Calculator (`Punnett`)
Select `P1` and `P2` parents or toggle individual gene pills (`BB` / `Bb` / `bb`), flip F1 self-breeds (`Breed F1 x F1`), and inspect exact offspring `Total %` and `Pure %` probabilities.

![GCE Punnett Calculator](docs/screenshots/14-gce-wiki-punnett.png)

---

### 5. Cultivation Breeding Wiki

#### Primal Starter Plants & Cross-Breeding Guide
Documents where every Tier 0 Primal Starter Plant drops (`Air`, `Darkness`, `Earth`, `Fire`, `Light`, `Power`, `Water`) alongside exact Crop Sticks cross-breeding and spread probabilities.

![Cultivation Breeding Guide](docs/screenshots/15-cultivation-wiki-guide.png)

#### Breeding Tree & Full T0→Target Step Chain (`Tree (89)`)
Browse all `89` Cultivation plants across `T0–T8` to inspect growth rate, Cloche yield, direct parents (e.g., `Lapis + Wealth` for `Diamond`), and the complete multi-step `Chain T0->Target`.

![Cultivation Breeding Tree](docs/screenshots/16-cultivation-wiki-tree.png)

#### Interactive Cross & Propagation Simulator (`Breeder`)
Test any `P1 × P2` pair while adjusting `Lv`, `Spd`, and `Str` (`1–10`) to simulate Crop Stick `Child %` vs `Spread %`, Cloche/Propagator `Prop %` odds, and failure rates.

![Cultivation Breeder Simulator](docs/screenshots/17-cultivation-wiki-breeder.png)

---

### 6. SlimeTinker Trait Builder & Wiki

#### Interactive Tool & Armor Trait Builder
Mix and match `Head`, `Binder`, and `Rod` (or armor plates/gambesons/links) materials to preview combined SlimeTinker traits, smelting/crafting notes, and queue every required alloy/ingot directly into Multi Planner with **Plan All**.

![SlimeTinker Trait Builder](docs/screenshots/18-slimetinker-builder.png)

#### Searchable Effects Index (`Effects (145)`)
Filter all `145` part effects by slot (`Head`, `Bind`, `Rod`, `Plate`, `Gamb`, `Link`) and search keywords (`smelt`, `3x3`, `haste`, `fortune`, `heal`, `exp`), then load any material directly into the builder or jump to its recipe.

![SlimeTinker Effects Browser](docs/screenshots/19-slimetinker-effects.png)

#### Materials Reference (`Materials (57)`)
Browse all `57` Core, DynaTech, Networks, and Modifier materials to inspect alloy formulas, smelt units (`nugget (1u)`, `ingot (9u)`, `block (81u)`), and every part's unlocked trait.

![SlimeTinker Materials Browser](docs/screenshots/20-slimetinker-materials.png)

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
| Show Recipes | `R` |
| Show Uses | `U` |
| Bookmark Item | `A` |
| Add Item to Craft Planner | `P` |
| Open Craft Planner Menu | `V` |
| Toggle Planner HUD | `H` |
| Track Target Chest | `K` |
| Toggle Overlay | `Ctrl + O` *(or custom keybind)* |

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

## Requirements & Building from Source

- **Minecraft:**
  - `26.2` and `26.3` (`main`, Java 25+)
  - `26.1` / `26.1.1` / `26.1.2` (branch `mc/26.1`, Java 25+)
  - `26.4` / `26.4.x` (branch `mc/26.4`, Java 25+)
  - `1.21.11` (branch `mc/1.21.11`, Java 21+)
- **Mod Loader:** Fabric Loader (`>= 0.20.1` for `26.2`–`26.4`, `>= 0.18.4` for `26.1.x`, `>= 0.17.3` for `1.21.11`)
- **Required Dependency:** Fabric API
- **Optional Dependency:** Mod Menu

Build and run unit tests:

```bash
# Minecraft 26.2 (default)
./gradlew test build

# Minecraft 26.3
./gradlew -Pmc=26.3 test build
```

---

## License

Licensed under the [MIT License](LICENSE).
