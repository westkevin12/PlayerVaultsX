# Migration Guide

## Upgrading to v1.0.4 (Paper 26.3+ & Java 25+)

1. Ensure your server is running **Paper 26.3+** on **Java 25+**.
2. Back up your `plugins/PlayerVaults` folder (and database, if using MySQL/MongoDB).
3. Replace your old `PlayerVaultsX.jar` with `PlayerVaultsX.jar` **v1.0.4** and restart.
4. **No data migration is required**: existing vaults saved in flat-file, MySQL, or MongoDB (including legacy line-wrapped Base64 payloads) load automatically.

---

## Migrating Between Storage Backends

### 1. Backup First

Always create a full backup of your `plugins/PlayerVaults` folder and database before switching storage backends.

### 2. Switching to MySQL / MariaDB (Recommended for Networks)

1. Stop the server.
2. Edit `config.conf`: set `storage.storageType = "mysql"` and fill in your credentials under `storage.mysql`:
   ```hocon
   storage {
     storageType = "mysql"
     mysql {
       host = "localhost"
       port = 3306
       database = "playervaults"
       username = "vault_admin"
       password = "secure_password"
     }
   }
   ```
3. Start the server.
4. If you have existing flat-file vaults to import into MySQL, run:
   ```text
   /pvconvert storage mysql
   ```

### 3. Switching to MongoDB

1. Configure `storage.storageType = "mongodb"` and your connection details under `storage.mongo` in `config.conf`:
   ```hocon
   storage {
     storageType = "mongodb"
     mongo {
       connectionUri = "mongodb://localhost:27017"
       database = "playervaults"
       collection = "vaults"
     }
   }
   ```
2. Before switching `storageType` away from your previous backend (e.g. while still running `flatfile` or `mysql`), run:
   ```text
   /pvconvert storage mongo
   ```
3. Then set `storage.storageType = "mongodb"` and restart the server.

### 4. Exporting Back to FlatFile

While connected to your database backend, run:
```text
/pvconvert storage file
```
Vaults will be exported to `plugins/PlayerVaults/vaults_new/`.

---

## Common Issues

- **Missing Items after legacy upgrade?** Ensure you did not delete the `uuidvaults` folder before the first startup conversion completed.
- **Connection Errors?** Verify your `storage.mysql` or `storage.mongo` credentials, database permissions, and firewall rules.
- **Locked Vaults on Redis Networks?** Use `/pv unlock <player> <#>` as an admin to clear a stale lock.
