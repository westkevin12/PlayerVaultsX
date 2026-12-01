# PlayerVaultsX v1.0.4 Release Notes

This release brings full **Paper 26.3**, **Java 25**, and **Adventure 5.2** compatibility, resolves critical vault-opening failures on modern Paper servers (including SnakeYAML 2.6's removal of `Base64Coder`), and hardens async vault loading and testing for CI/CD.

## 🚨 Breaking Requirements

- **Server**: Now targets **Paper `26.3+`** (compiled against `paper-api:26.3.build.272-stable` and Adventure `5.2.0`), **dropping Minecraft 1.21 and Spigot support**.
- **Java**: Requires **Java 25+** (updated Maven compiler release and GitHub Actions CI/CD to Temurin JDK 25).
- **Still on 1.21.x / Java 21?** Stay on **[v1.0.3](https://github.com/westkevin12/PlayerVaultsX/releases/tag/v1.0.3)**, which is the final release supporting Minecraft 1.21.x and Java 21.

## 🐛 Critical Fixes (Paper 26.3 Vault Opening & Serialization)

- **SnakeYAML 2.6 Compatibility (`NoClassDefFoundError: Base64Coder`)**:
  - Replaced all calls to SnakeYAML's removed internal `org.yaml.snakeyaml.external.biz.base64Coder.Base64Coder` in `CardboardBoxSerialization` and `Conversion` with standard `java.util.Base64`.
  - Uses `Base64.getMimeDecoder().decode(...)` for 100% backwards-compatible loading of existing line-wrapped vault payloads and `Base64.getEncoder().encodeToString(...)` for saving.
- **Native Paper Item Serialization**:
  - Updated `CardboardBoxSerialization` to prefer Paper's native `ItemStack#serializeAsBytes()` and `ItemStack.deserializeBytes(...)` with `CardboardBox` fallback and compact empty-slot handling.
- **Thread-Safe Async Vault Loading & UI Opening**:
  - Refactored `VaultManager`, `VaultOperations`, `VaultSelector`, and `VaultSearcher` so **only raw storage I/O** runs asynchronously, while permission checks, world scope resolution, `ItemStack` deserialization, `Bukkit.createInventory(...)`, and `player.openInventory(...)` execute on the player's entity scheduler (`player.getScheduler()`).
  - Attached full `Throwable` logging and `.exceptionally(...)` handlers to async vault pipelines so runtime/linkage errors are never silently swallowed.
- **Locking, Scoping & Title Fixes**:
  - Fixed vault title rendering by deserializing legacy `§`-formatted titles into Adventure `Component`s via `LegacyComponentSerializer` instead of wrapping raw `§` codes in `Component.text(...)`.
  - Released storage locks and discarded snapshots properly when a player disconnects, an entity task retires, an inventory open is cancelled, or an economy check fails.
  - Preserved resolved world scopes across `VaultViewInfo`, `openInventories`, and `Listeners#saveVault`, attached `VaultHolder#setInventory` for existing vaults, and added stale `inVault` cleanup in `VaultCommand`.
  - Fixed custom model data item-blocking checks in `Listeners` to use `ItemMeta#hasCustomModelDataComponent()` instead of a non-null check on `getCustomModelDataComponent()`.

## 🛠️ API Modernization, Testing & Code Quality

- **Paper & Adventure 5.2 API Migration**:
  - Replaced deprecated Spigot/Bukkit APIs (`ChatColor`, `Plugin#getDescription()`, `Registry.ENCHANTMENT`, `InventoryView#getTitle()`, string-based `createInventory`/`ItemMeta` names & lore, and `ItemMeta#setCustomModelData`) with native Paper/Adventure `Component`, `PluginMeta`, `RegistryAccess`, and `CustomModelDataComponent` APIs.
  - Dispatched messages natively via `CommandSender#sendMessage(Component)` in `ComponentDispatcher`.
- **Dependency Updates**:
  - Updated **MariaDB Connector/J** (`3.5.1` → `3.5.11`), **HikariCP** (`7.0.2` → `7.1.0`), **MongoDB Sync Driver** (`5.1.0` → `5.15.0`), **Typesafe Config** (`1.4.5` → `1.4.10`), **CardboardBox** (`3.0.6` → `3.1.0`), and **PlaceholderAPI** (`2.12.2` → `2.12.3`).
- **Testing & CI/CD**:
  - Replaced `MockBukkit-v1.21` with **[MockMC](https://github.com/SecondLifeGaming/MockMC) (`io.github.secondlifegaming:mockmc-v26.3:0.1.3`)**, **JUnit Jupiter `6.1.3`**, **Mockito `5.25.0`**, and **Maven Surefire `3.6.1`**.
  - Added a regression test in `ComplexItemTest` verifying legacy line-wrapped Base64 vault decoding.
  - Updated `maven-shade-plugin` (`3.6.2` with ASM `9.11.1`), `maven-compiler-plugin` (`3.16.0`), `maven-jar-plugin` (`3.5.1`), `maven-resources-plugin` (`3.5.0`), `maven-clean-plugin` (`3.5.0`), and `.github/workflows/deploy.yml` to Temurin JDK 25.
- **Cleanups & Null Safety**:
  - Refactored commands (`VaultCommand`, `HelpMeCommand`, `BackupCommand`, `RestoreCommand`), `MySQLStorageProvider`, `Conversion`, and all vault converters (`AxVaults`, `AxVaults2`, `EnderVaults`, `FairyVaults`, `UniVaults`, `VanillaEnderChest`, `XVaults`), added null-safe command registration in `PlayerVaults`
