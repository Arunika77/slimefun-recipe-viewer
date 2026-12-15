<p align="center">
  <img src="src/main/resources/assets/slimefunrecipeviewer/icon.png" width="128" alt="Slimefun Recipe Viewer">
</p>

# Slimefun Recipe Viewer

**Slimefun Recipe Viewer** is a **100% client-side** Fabric mod for **Minecraft 26.2** that brings a JEI-style recipe browser, recursive multi-item craft planner, live crafting HUD, and built-in addon wikis to **Slimefun4** servers — no server-side installation required.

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

- **Minecraft:** 26.2
- **Mod Loader:** Fabric Loader `>= 0.20.1` (Java 25+)
- **Required Dependency:** Fabric API
- **Optional Dependency:** Mod Menu

Build and run unit tests:

```bash
./gradlew test build
```

---

## License

Licensed under the [MIT License](LICENSE).
