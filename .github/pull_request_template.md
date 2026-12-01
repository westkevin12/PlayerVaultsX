## Description

<!-- Describe your changes in detail -->

## Architectural Checklist

<!-- You must check these boxes before your PR will be reviewed -->

- [ ] **Java 25 & Paper 26.3 Verified**: I have verified this code compiles and passes `mvn clean verify` on Java 25.
- [ ] **No Unsafe / Legacy Internals**: I have not utilized `sun.misc.Unsafe`, legacy `ChatColor`, or SnakeYAML internal APIs.
- [ ] **Adventure API**: Text changes use MiniMessage/Adventure Components.
- [ ] **Thread Safety**: Bukkit/Paper inventory and item APIs run on the entity/main thread, not async threads.
- [ ] **Storage Strategy**: (If applicable) I have respected the `StorageProvider` interface pattern.

## Related Issue

<!-- Link to the issue this PR closes -->

Closes #
