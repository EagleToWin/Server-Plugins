# CrownMace Plugin Specification (`:plugins:crown-mace`)

## Core Concept
Item-bound crown system: whoever holds the **Royal Mace** (`Material.MACE`) is the **King**. Only one Mace can exist at a time, and only one player ever holds the King state.

## Weapon Spec (`createKingMace()`)
- **Item:** `Material.MACE` named **Royal Mace** (gold, non-italic)
- **Data Components:** `Enchantment.WIND_BURST` (Level 1), `Enchantment.DENSITY` (Level 5), `DataComponentTypes.UNBREAKABLE`

## Mechanics & Rules
1. **Dynamic King Sync (`syncKing()`):**
   - Scans online players every 5 ticks and on inventory/drop/pickup/join/quit events.
   - Active holder receives `setGlowing(true)` + `crownmace_king` scoreboard team (`NamedTextColor.GOLD`) for a gold outline.
   - Dropping (`Q`) or disconnecting (`PlayerQuitEvent`) drops the Mace at the player's location and immediately strips King status and bonuses.
2. **Killstreak Hearts & Conditional Royal Blessings:**
   - Base health starts at **10 hearts (`20.0` HP)**; each PvP kill by the King grants **+1 heart (`+2.0` HP)** up to **20 hearts (`40.0` HP)** max.
   - **Blessing Buffs (`grantRoyalBuffs()`):** Regen II (20s), Absorption IV (2m), Resistance I (5m), Fire Resistance I (5m), Strength I (2m), Speed I (2m).
   - **Anti-Abuse Trigger (`kingKilledPendingClaim`):** Blessings are **only** granted on a King PvP kill OR when a player picks up the Mace **after the previous King died** (`PlayerDeathEvent`). Dropping and re-picking up your own Mace does not re-trigger buffs.
3. **Item Protection & Anti-Storage:**
   - **Droppable, never storable:** Players can drop the Mace (`Q`), but cannot place it in chests, barrels, shulkers, hoppers, bundles, or item frames (`InventoryClickEvent`, `InventoryDragEvent`, `InventoryMoveItemEvent`, `PlayerInteractEntityEvent`).
   - **No crafting:** `PrepareItemCraftEvent` and `CrafterCraftEvent` block crafting extra Maces.
   - **Indestructible ground item (`protectDroppedMace()`):** Dropped Mace is invulnerable, has unlimited lifetime (`setUnlimitedLifetime(true)`), glows, teleports up if dropped into the void, and emits a 60-block vertical gold particle beam (`spawnBeam()`).

## Admin Commands
- `/setking [player]` (`crownmace.admin`): Purges existing Maces and gives a fresh Royal Mace to the target (or sender).
- `/clearcrown` (`crownmace.admin`): Purges all Maces and resets the throne.
