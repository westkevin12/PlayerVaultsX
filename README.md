# PlayerVaultsX (Modern Edition)

![Paper Version](https://img.shields.io/badge/Paper-26.3-orange?style=for-the-badge&logo=minecraft)
![Java Version](https://img.shields.io/badge/Java-25-red?style=for-the-badge&logo=openjdk)
[![Build Status](https://github.com/westkevin12/PlayerVaultsX/actions/workflows/deploy.yml/badge.svg)](https://github.com/westkevin12/PlayerVaultsX/actions/workflows/deploy.yml)
[![Version](https://img.shields.io/badge/Version-1.0.4-blue?style=for-the-badge)](https://github.com/westkevin12/PlayerVaultsX)

> [!IMPORTANT]
> **Modern Paper 26.3+ Architecture**
> Starting with **v1.0.4**, PlayerVaultsX targets **Paper 26.3+** and **Java 25+** (dropping Minecraft 1.21 / Spigot support). If you are running Minecraft **1.21.x** or **Java 21**, use **[v1.0.3](https://github.com/westkevin12/PlayerVaultsX/releases/tag/v1.0.3)**.

## 📋 Version Support

| PlayerVaultsX Version | Server Software | Minecraft Version | Java Version | Status |
| --- | --- | --- | --- | --- |
| **1.0.4+** | Paper (and forks) | **26.3+** | **Java 25+** | ✅ Active |
| **1.0.3** | Paper / Spigot | **1.21.x** (up to 1.21.11) | **Java 21+** | 🧊 Final 1.21 release |
| **< 1.0.3** | Paper / Spigot | 1.21.x | Java 21+ | ❌ Unsupported |

## 🚀 Why this Fork?

This version is designed for **Large Networks** running modern Paper servers that require database-backed reliability and thread-safe performance.

### Key Technical Enhancements

- **Pluggable Storage Engine**: Uses a strict Strategy Pattern. Swap between high-speed FlatFile, **MySQL/MariaDB**, or **MongoDB** via config.
- **Paper 26.3 & Entity-Scheduler Safe**: Runs only raw storage I/O asynchronously while performing inventory creation, item deserialization, and opening on the player's entity scheduler (`player.getScheduler()`).
- **Native Adventure 5 UI**: Full MiniMessage and Adventure `Component` support for chat messages, vault titles, selector GUIs, and search results.
- **Future-Proof Serialization**: Uses Paper's native `ItemStack#serializeAsBytes()` / `ItemStack.deserializeBytes()` (with **CardboardBox** fallback) and standard `java.util.Base64` (`getMimeDecoder()` for 100% backwards compatibility with existing vaults, free of removed SnakeYAML internals).
- **Redis Caching & Cross-Server Locking**: Asynchronous Redis layer with Pub/Sub support prevents data corruption and dupe exploits across BungeeCord/Velocity networks.
- **Cloud Backups**: Built-in, zero-dependency S3 client for automated off-site backups to AWS, MinIO, or DigitalOcean Spaces.
- **Visual Selector GUI**: Navigate vaults via a paginated GUI with custom icons and `CustomModelDataComponent` support (`/pv ui` or `/pv selector`).
- **Interactive Search**: Instantly search all vaults for items via command (`/pv search <item>`) or via the chat search prompt in the selector GUI.

## 🛠 Storage Strategy Architecture

The core logic is decoupled from the storage layer. Developers can extend storage capabilities by implementing `StorageProvider`:

```mermaid
graph LR
    A[PlayerVaults Core] --> B{StorageProvider}
    B --> C[FileStorage]
    B --> D[MySQLStorage]
    B --> F[MongoDBStorage]
    B --> E[Redis Cache]
    A --> G[S3 Backup Service]
```

## 📥 Installation

1. **Requirements**: **Paper 26.3+** and **[Java 25+](https://adoptium.net/)** are required.
2. Drop `PlayerVaultsX.jar` into your `/plugins/` directory.
3. Configure your backend in `config.conf`.

### Database Configuration (Recommended for Networks)

To move away from legacy `.yml` storage, configure `storageType` and the `mysql` section in `config.conf`:

```hocon
storage {
  storageType = "mysql"
  mysql {
    host = "localhost"
    port = 3306
    database = "playervaults"
    username = "vault_admin"
    password = "secure_password"
    useSSL = false
  }
}
```

Supported `storageType` values: `flatfile`, `mysql`, `mongodb` (with optional `storage.redis`, `storage.s3`, and `storage.scoping` blocks).

## 🔄 Migration

Upgrading from a legacy version? Check out our [Migration Guide](MIGRATION.md) for instructions on moving your data to MySQL or MongoDB safely. Existing vaults serialized with older versions (including line-wrapped Base64 data) load automatically with no manual migration required.

## ⌨️ Commands & Permissions

| Command                          | Permission                       | Purpose                                      |
| -------------------------------- | -------------------------------- | -------------------------------------------- |
| `/pv <#>`                        | `playervaults.amount.<#>`        | Open a specific vault (requires `commands.use`). |
| `/pv <user> <#>`                 | `playervaults.admin`             | View/Edit another player's vault.            |
| `/pv <user> <#> -r`              | `playervaults.admin`             | **Read-Only** inspector mode (`-r`, `-i`, `inspect`). |
| `/pv <user> list`                | `playervaults.admin`             | List a player's existing vault numbers.      |
| `/pv ui` (or `/pvselector`)      | `playervaults.commands.selector` | Open the Visual Vault Selector GUI.          |
| `/pv icon <#>` (or `/pvicon`)    | `playervaults.commands.icon`     | Set a custom icon for your vault.            |
| `/pv search <text>` (`/pvsearch`)| `playervaults.commands.search`   | Search for items across all vaults.          |
| `/pvdel <#>`                     | `playervaults.delete`            | Wipe a vault's contents.                     |
| `/pv unlock <user> <#>`          | `playervaults.admin`             | Force unlock a specific vault lock.          |
| `/pvsign`                        | `playervaults.signs.set`         | Create/manage vault signs.                   |
| `/pvconvert <plugin \| storage>` | `playervaults.convert`           | Convert other vault plugins or storage backends. |
| `/pvbackup` / `/pvrestore`       | `playervaults.admin`             | Trigger or list/download S3 backups.         |
| `/pvreload`                      | `playervaults.admin`             | Reload configuration, language, and signs.   |

## 🏗 Building & Testing

Requires **JDK 25** and Maven. Unit tests run against Paper 26.3 APIs using [MockMC](https://github.com/SecondLifeGaming/MockMC):

```bash
mvn clean verify
```

## 📜 Credits

- **Original Author**: drtshock (Original PlayerVaults concept)
- **Modernization & Lead Developer**: [westkevin12](https://github.com/westkevin12)
