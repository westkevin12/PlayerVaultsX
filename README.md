# PlayerVaultsX (Modern Edition)

![Paper Version](https://img.shields.io/badge/Paper-26.3-orange?style=for-the-badge&logo=minecraft)
![Java Version](https://img.shields.io/badge/Java-25-red?style=for-the-badge&logo=openjdk)
[![Build Status](https://github.com/westkevin12/PlayerVaultsX/actions/workflows/deploy.yml/badge.svg)](https://github.com/westkevin12/PlayerVaultsX/actions/workflows/deploy.yml)
[![Version](https://img.shields.io/badge/Version-1.0.4-blue?style=for-the-badge)](https://github.com/westkevin12/PlayerVaultsX)

> [!IMPORTANT]
> **Modern Paper 26.3+ Architecture**
> This fork modernizes the original PlayerVaultsX for **Paper 26.3+** and **Java 25**. It removes legacy Spigot/SnakeYAML technical debt in favor of native Paper APIs, Adventure 5 Components, entity-scheduler-safe vault loading, and database-backed network reliability.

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

To move away from legacy `.yml` storage, set your provider to `mysql`:

```hocon
storage {
  type = "mysql"
  host = "localhost"
  port = 3306
  database = "playervaults"
  username = "vault_admin"
  password = "secure_password"
}
```

## 🔄 Migration

Upgrading from a legacy version? Check out our [Migration Guide](MIGRATION.md) for instructions on moving your data to MySQL safely. Existing vaults serialized with older versions (including line-wrapped Base64 data) load automatically with no manual migration required.

## ⌨️ Commands & Permissions

| Command             | Permission                      | Purpose                             |
| ------------------- | ------------------------------- | ----------------------------------- |
| `/pv <#>`           | `playervaults.amount.<#>`       | Open a specific vault.              |
| `/pv <user> <#>`    | `playervaults.admin`            | View/Edit another player's vault.   |
| `/pv <u...> -r`     | `playervaults.admin`            | **ReadOnly** Inspector Mode.        |
| `/pv ui`            | `playervaults.commands.selector`| Open the Visual Vault Selector GUI. |
| `/pv icon <#>`      | `playervaults.commands.icon`    | Set a custom icon for your vault.   |
| `/pv search <text>` | `playervaults.commands.search`  | Search for items across all vaults. |
| `/pvdel <#>`        | `playervaults.delete`           | Wipe a vault's contents.            |
| `/pv unlock <u...>` | `playervaults.admin`            | Force unlock a specific vault.      |
| `/pvconvert`        | `playervaults.convert`          | Migrate data (e.g., `EnderChest`).  |

## 🏗 Building & Testing

Requires **JDK 25** and Maven. Unit tests run against Paper 26.3 APIs using [MockMC](https://github.com/SecondLifeGaming/MockMC):

```bash
mvn clean verify
```

## 📜 Credits

- **Original Author**: drtshock (Original PlayerVaults concept)
- **Modernization & Lead Developer**: [westkevin12](https://github.com/westkevin12)
