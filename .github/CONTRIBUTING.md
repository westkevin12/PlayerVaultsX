# Contributing to PlayerVaultsX

Thank you for your interest in contributing to the modern fork of PlayerVaultsX!

## 🏗 Architectural Standards

To maintain the performance and stability goals of this fork, all contributions must adhere to the following strict standards:

1.  **Java 25 & Paper 26.3+ Native**: Use modern Java 25 and Paper API features (Records, Pattern Matching, Entity Schedulers) where appropriate.
2.  **No Unsafe / Removed Internals**: Do not introduce `sun.misc.Unsafe`, legacy `ChatColor`, or SnakeYAML's removed `Base64Coder` (use `java.util.Base64`).
3.  **Thread Safety**: Run only raw storage I/O asynchronously; perform Bukkit/Paper inventory creation, `ItemStack` deserialization, and UI opening on the player's entity scheduler (`player.getScheduler()`).
4.  **Strategy Pattern**: If touching the storage layer, you **must** implement the `StorageProvider` interface properly. Do not hardcode SQL or File logic in the core plugin classes.
5.  **Adventure 5 API**: All user-facing text must use the [Adventure](https://docs.advntr.dev/) library (MiniMessage / Components) for formatting.

## 🛠 Setup

1.  Fork the repo.
2.  Open in IDE with **JDK 25**.
3.  Run `mvn clean verify` to compile and run the test suite (powered by [MockMC](https://github.com/SecondLifeGaming/MockMC)).

## 🚀 Pull Request Process

1.  Ensure your code builds successfully.
2.  Update `release-notes.md` if your change is user-facing.
3.  Fill out the Pull Request Template completely.
