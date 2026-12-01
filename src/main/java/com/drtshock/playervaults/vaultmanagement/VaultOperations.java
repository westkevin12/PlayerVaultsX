/*
 * PlayerVaultsX
 * Copyright (C) 2013 Trent Hensler
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.drtshock.playervaults.vaultmanagement;

import com.drtshock.playervaults.PlayerVaults;
import com.drtshock.playervaults.util.Logger;
import com.drtshock.playervaults.util.Permission;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import com.drtshock.playervaults.storage.StorageException;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public class VaultOperations {
    private static final String KEY_VAULT = "vault";
    private static final String KEY_PLAYER = "player";

    private static final AtomicBoolean LOCKED = new AtomicBoolean(false);

    /**
     * Gets whether or not player vaults are locked
     *
     * @return true if locked, false otherwise
     */
    public static boolean isLocked() {
        return LOCKED.get();
    }

    /**
     * Sets whether or not player vaults are locked. If set to true, this will kick
     * anyone who is currently using their
     * vaults out.
     *
     * @param locked true for locked, false otherwise
     */
    public static void setLocked(boolean locked) {
        LOCKED.set(locked);

        if (locked) {
            for (Player player : PlayerVaults.getInstance().getServer().getOnlinePlayers()) {
                if (player == null)
                    continue;
                if (player.getOpenInventory() != null) {
                    InventoryView view = player.getOpenInventory();
                    if (view.getTopInventory() != null && view.getTopInventory().getHolder() instanceof VaultHolder) {
                        player.closeInventory();
                        PlayerVaults.getInstance().getTL().locked().title().send(player);
                    }
                }
            }
        }
    }

    /**
     * Gets an offline player by name or UUID.
     *
     * @param name The name or UUID of the player to get.
     * @return The OfflinePlayer object, or null if not found.
     */
    public static OfflinePlayer getTargetPlayer(String name) {
        Player onlinePlayer = Bukkit.getPlayerExact(name);
        if (onlinePlayer != null) {
            return onlinePlayer;
        }
        try {
            UUID uuid = UUID.fromString(name);
            return Bukkit.getOfflinePlayer(uuid);
        } catch (IllegalArgumentException e) {
            // It's not a UUID, so let's try it as a name (the deprecated way)
            return Bukkit.getOfflinePlayer(name);
        }
    }

    /**
     * Check whether or not the player has permission to open the requested vault.
     *
     * @param sender The person to check.
     * @param number The vault number.
     * @return Whether or not they have permission.
     */
    public static boolean checkPerms(CommandSender sender, int number) {
        for (int x = number; x <= PlayerVaults.getInstance().getMaxVaultAmountPermTest(); x++) {
            if (sender.hasPermission(Permission.amount(x))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Get the max size vault a player is allowed to have.
     *
     * @param name that is having his permissions checked.
     * @return max size as integer. If no max size is set then it will default to
     *         the configured default.
     */
    public static int getMaxVaultSize(String name) {
        try {
            UUID uuid = UUID.fromString(name);
            return getMaxVaultSize(Bukkit.getOfflinePlayer(uuid));
        } catch (Exception e) {
            // Not a UUID
        }

        return PlayerVaults.getInstance().getDefaultVaultSize();
    }

    /**
     * Get the max size vault a player is allowed to have.
     *
     * @param player that is having his permissions checked.
     * @return max size as integer. If no max size is set then it will default to
     *         the configured default.
     */
    public static int getMaxVaultSize(OfflinePlayer player) {
        if (player == null || !player.isOnline()) {
            return 6 * 9;
        }
        Player onlinePlayer = player.getPlayer();
        if (onlinePlayer == null) {
            return 6 * 9;
        }
        for (int i = 6; i != 0; i--) {
            if (onlinePlayer.hasPermission(Permission.size(i))) {
                return i * 9;
            }
        }
        return PlayerVaults.getInstance().getDefaultVaultSize();
    }

    /**
     * Open a player's own vault.
     *
     * @param player The player to open to.
     * @param arg    The vault number to open.
     */
    public static void openOwnVault(Player player, String arg) {
        openOwnVaultE(player, arg, false, true);
    }

    public static void openOwnVaultSign(Player player, String arg) {
        openOwnVaultE(player, arg, true, false);
    }

    private static void openOwnVaultE(Player player, String arg, boolean free, boolean send) {
        if (isLocked()) {
            return;
        }
        if (player.isSleeping() || player.isDead() || !player.isOnline()) {
            return;
        }
        int number;
        try {
            number = Integer.parseInt(arg);
            if (number < 1) {
                return;
            }
        } catch (NumberFormatException nfe) {
            PlayerVaults.getInstance().getTL().mustBeNumber().title().send(player);
            return;
        }

        if (checkPerms(player, number)) {
            final int finalNumber = number;
            final UUID playerUuid = player.getUniqueId();
            final String playerName = player.getName();
            final int vaultSize = getMaxVaultSize(player);
            final String scope = VaultManager.getInstance().resolveScope(player);
            final VaultViewInfo preInfo = new VaultViewInfo(playerUuid.toString(), finalNumber, scope);

            // Fast path on main/entity thread if already open
            @Nullable Inventory alreadyOpen = PlayerVaults.getInstance().getOpenInventories().get(preInfo.toString());
            if (alreadyOpen != null) {
                openLoadedOwnVault(player, playerUuid, finalNumber, arg, scope,
                        new VaultManager.LoadedVault(alreadyOpen, true), true, free, send);
                return;
            }

            // Perform ONLY storage I/O asynchronously; create Inventory & deserialize items on the player's entity thread.
            java.util.concurrent.CompletableFuture.supplyAsync(() -> {
                try {
                    return VaultManager.getInstance().fetchOwnVaultData(playerUuid, playerName, finalNumber, scope);
                } catch (Throwable t) {
                    Logger.severe("Throwable while fetching vault " + finalNumber + " for " + playerName + ": " + t);
                    PlayerVaults.getInstance().getLogger().log(java.util.logging.Level.SEVERE, "Vault fetch failure", t);
                    return new VaultManager.RawVaultData(VaultManager.RawVaultStatus.ERROR, null, scope, null);
                }
            }).thenAccept(raw -> {
                Runnable onRetired = () -> {
                    if (raw.status() == VaultManager.RawVaultStatus.OK && raw.alreadyOpen() == null) {
                        VaultManager.getInstance().forceUnlock(playerUuid, finalNumber, raw.scope());
                    }
                };
                player.getScheduler().run(PlayerVaults.getInstance(), task -> {
                    if (raw.status() == VaultManager.RawVaultStatus.ERROR) {
                        if (player.isOnline()) {
                            PlayerVaults.getInstance().getTL().storageLoadError().title().send(player);
                        }
                        return;
                    }
                    if (raw.status() == VaultManager.RawVaultStatus.LOCKED) {
                        if (player.isOnline()) {
                            com.drtshock.playervaults.util.ComponentDispatcher.send(player,
                                    net.kyori.adventure.text.Component.text("Vault is currently locked by another session.")
                                            .color(net.kyori.adventure.text.format.NamedTextColor.RED));
                        }
                        return;
                    }
                    if (!player.isOnline()) {
                        onRetired.run();
                        return;
                    }

                    VaultManager.@Nullable LoadedVault loadedVault;
                    try {
                        loadedVault = VaultManager.getInstance().buildOwnVaultInventory(
                                playerUuid, finalNumber, vaultSize, raw.scope(), raw.data());
                    } catch (Throwable t) {
                        Logger.severe("Throwable while building vault " + finalNumber + " for " + playerName + ": " + t);
                        PlayerVaults.getInstance().getLogger().log(java.util.logging.Level.SEVERE, "Vault build failure", t);
                        VaultManager.getInstance().forceUnlock(playerUuid, finalNumber, raw.scope());
                        PlayerVaults.getInstance().getTL().storageLoadError().title().send(player);
                        return;
                    }

                    if (loadedVault == null) {
                        Logger.warn(String.format(
                                "Failed to open vault %d for %s (build returned null; see earlier errors).",
                                finalNumber, playerName));
                        PlayerVaults.getInstance().getTL().storageLoadError().title().send(player);
                        return;
                    }

                    openLoadedOwnVault(player, playerUuid, finalNumber, arg, raw.scope(), loadedVault, false, free, send);
                }, onRetired);
            }).exceptionally(ex -> {
                Logger.severe("Unhandled async failure opening vault " + finalNumber + " for " + playerName + ": " + ex);
                PlayerVaults.getInstance().getLogger().log(java.util.logging.Level.SEVERE, "Vault open pipeline failure", ex);
                return null;
            });
        } else {
            PlayerVaults.getInstance().getTL().noPerms().title().send(player);
        }
    }

    private static void openLoadedOwnVault(Player player, UUID playerUuid, int number, String arg, String scope,
            VaultManager.LoadedVault loadedVault, boolean wasAlreadyOpen, boolean free, boolean send) {
        @NonNull Inventory inv = loadedVault.inventory();
        if (free || EconomyOperations.payToOpen(player, number, loadedVault.existed())) {
            InventoryView view = player.openInventory(inv);
            if (view == null) {
                Logger.debug(String.format("Cancelled opening vault %s for %s from an outside source.", arg,
                        player.getName()));
                if (!wasAlreadyOpen) {
                    VaultManager.getInstance().discardSnapshot(playerUuid.toString(), number, scope);
                }
                return;
            }

            VaultViewInfo info = new VaultViewInfo(playerUuid.toString(), number, scope);
            PlayerVaults.getInstance().getOpenInventories().put(info.toString(), inv);
            PlayerVaults.getInstance().getInVault().put(playerUuid.toString(), info);

            if (send) {
                PlayerVaults.getInstance().getTL().openVault().title().with(KEY_VAULT, arg).send(player);
            }
        } else {
            if (!wasAlreadyOpen) {
                VaultManager.getInstance().discardSnapshot(playerUuid.toString(), number, scope);
            }
            PlayerVaults.getInstance().getTL().insufficientFunds().title().send(player);
        }
    }

    /**
     * Open a player's own vault. If player is using a command, they'll need the
     * required permission.
     *
     * @param player    The player to open to.
     * @param arg       The vault number to open.
     * @param isCommand - if player is opening via a command or not.
     */
    public static void openOwnVault(Player player, String arg, boolean isCommand) {
        if (!isCommand || player.hasPermission(Permission.COMMANDS_USE)) {
            openOwnVault(player, arg);
            return;
        }
        PlayerVaults.getInstance().getTL().noPerms().title().send(player);
    }

    /**
     * Open another player's vault.
     *
     * @param player     The player to open to.
     * @param vaultOwner The name of the vault owner.
     * @param arg        The vault number to open.
     */
    public static void openOtherVault(Player player, String vaultOwner, String arg) {
        openOtherVault(player, vaultOwner, arg, true, false);
    }

    public static void openOtherVault(Player player, String vaultOwner, String arg, boolean send) {
        openOtherVault(player, vaultOwner, arg, send, false);
    }

    public static void openOtherVault(Player player, String vaultOwner, String arg, boolean send, boolean readOnly) {
        if (isLocked()) {
            return;
        }

        if (player.isSleeping() || player.isDead() || !player.isOnline()) {
            return;
        }

        int number = 0;
        try {
            number = Integer.parseInt(arg);
            if (number < 1) {
                PlayerVaults.getInstance().getTL().mustBeNumber().title().send(player);
                return;
            }
        } catch (NumberFormatException nfe) {
            PlayerVaults.getInstance().getTL().mustBeNumber().title().send(player);
            return;
        }

        final int finalNumber = number;
        final String scope = "global";

        OfflinePlayer targetOffline = getTargetPlayer(vaultOwner);
        if (targetOffline == null || !targetOffline.hasPlayedBefore()) {
            PlayerVaults.getInstance().getTL().noOwnerFound().title().with(KEY_PLAYER, vaultOwner).send(player);
            return;
        }
        final UUID holderUuid = targetOffline.getUniqueId();
        final String resolvedName = targetOffline.getName() != null ? targetOffline.getName() : vaultOwner;
        final int vaultSize = getMaxVaultSize(targetOffline);

        VaultViewInfo preInfo = new VaultViewInfo(vaultOwner, finalNumber, readOnly, scope);
        @Nullable Inventory alreadyOpen = PlayerVaults.getInstance().getOpenInventories().get(preInfo.toString());
        if (alreadyOpen != null) {
            InventoryView view = player.openInventory(alreadyOpen);
            if (view != null) {
                if (send) {
                    PlayerVaults.getInstance().getTL().openOtherVault().title().with(KEY_VAULT, arg)
                            .with(KEY_PLAYER, resolvedName).send(player);
                }
                PlayerVaults.getInstance().getInVault().put(player.getUniqueId().toString(), preInfo);
            }
            return;
        }

        java.util.concurrent.CompletableFuture.supplyAsync(() -> {
            try {
                return VaultManager.getInstance().fetchOtherVaultData(holderUuid, vaultOwner, finalNumber, scope);
            } catch (Throwable t) {
                Logger.severe("Throwable while fetching other vault " + finalNumber + " for " + vaultOwner + ": " + t);
                PlayerVaults.getInstance().getLogger().log(java.util.logging.Level.SEVERE, "Other vault fetch failure", t);
                return new VaultManager.RawVaultData(VaultManager.RawVaultStatus.ERROR, null, scope, null);
            }
        }).thenAccept(raw -> {
            player.getScheduler().run(PlayerVaults.getInstance(), task -> {
                if (!player.isOnline())
                    return;

                if (raw.status() == VaultManager.RawVaultStatus.ERROR) {
                    PlayerVaults.getInstance().getTL().storageLoadError().title().send(player);
                    PlayerVaults.getInstance().getLogger().warning("Error loading other vault for " + vaultOwner);
                    return;
                }

                @Nullable Inventory inv;
                try {
                    inv = VaultManager.getInstance().buildOtherVaultInventory(
                            holderUuid, vaultOwner, finalNumber, vaultSize, raw.scope(), raw.data());
                } catch (Throwable t) {
                    Logger.severe("Throwable while building other vault " + finalNumber + " for " + vaultOwner + ": " + t);
                    PlayerVaults.getInstance().getLogger().log(java.util.logging.Level.SEVERE, "Other vault build failure", t);
                    PlayerVaults.getInstance().getTL().storageLoadError().title().send(player);
                    return;
                }

                if (inv == null) {
                    PlayerVaults.getInstance().getTL().storageLoadError().title().send(player);
                    PlayerVaults.getInstance().getLogger().warning("Error loading other vault for " + vaultOwner);
                    return;
                }

                InventoryView view = player.openInventory(inv);
                if (view == null) {
                    return;
                }

                if (send) {
                    PlayerVaults.getInstance().getTL().openOtherVault().title().with(KEY_VAULT, arg)
                            .with(KEY_PLAYER, resolvedName).send(player);
                }

                VaultViewInfo info = new VaultViewInfo(vaultOwner, finalNumber, readOnly, raw.scope());
                PlayerVaults.getInstance().getInVault().put(player.getUniqueId().toString(), info);
                PlayerVaults.getInstance().getOpenInventories().put(info.toString(), inv);
            }, null);
        }).exceptionally(ex -> {
            Logger.severe("Unhandled async failure opening other vault " + finalNumber + " for " + vaultOwner + ": " + ex);
            PlayerVaults.getInstance().getLogger().log(java.util.logging.Level.SEVERE, "Other vault open pipeline failure", ex);
            return null;
        });
    }

    /**
     * Delete a player's own vault.
     *
     * @param player The player to delete.
     * @param arg    The vault number to delete.
     */
    public static void deleteOwnVault(Player player, String arg) {
        if (isLocked()) {
            return;
        }
        if (isNumber(arg)) {
            int number;
            try {
                number = Integer.parseInt(arg);
                if (number == 0) {
                    PlayerVaults.getInstance().getTL().mustBeNumber().title().send(player);
                    return;
                }
            } catch (NumberFormatException nfe) {
                PlayerVaults.getInstance().getTL().mustBeNumber().title().send(player);
                return;
            }

            int finalNumber = number;
            java.util.concurrent.CompletableFuture.supplyAsync(() -> {
                try {
                    return VaultManager.getInstance().vaultExists(player.getUniqueId().toString(), finalNumber);
                } catch (Exception e) {
                    return false;
                }
            }).thenAccept(exists -> {
                Bukkit.getScheduler().runTask(PlayerVaults.getInstance(), () -> {
                    if (!player.isOnline())
                        return;
                    if (EconomyOperations.refundOnDelete(player, finalNumber, exists)) {
                        // Refund success (or not needed)
                        // Now delete.

                        // We checked existence async, then refunded sync.
                        // If it doesn't exist, refundOnDelete(..., false) handles messaging player.
                        if (!exists)
                            return;

                        java.util.concurrent.CompletableFuture.runAsync(() -> {
                            try {
                                VaultManager.getInstance().deleteVault(player.getUniqueId().toString(), finalNumber);
                                Bukkit.getScheduler().runTask(PlayerVaults.getInstance(), () -> PlayerVaults
                                        .getInstance().getTL().deleteVault().title().with(KEY_VAULT, arg).send(player));
                            } catch (StorageException e) {
                                Bukkit.getScheduler().runTask(PlayerVaults.getInstance(), () -> {
                                    PlayerVaults.getInstance().getTL().storageSaveError().title().send(player);
                                    PlayerVaults.getInstance().getLogger().severe(String.format(
                                            "Error deleting own vault %d for %s: %s", finalNumber, player.getName(),
                                            e.getMessage()));
                                });
                            }
                        });
                    }
                });
            });

        } else {
            PlayerVaults.getInstance().getTL().mustBeNumber().title().send(player);
        }
    }

    /**
     * Delete a player's vault.
     *
     * @param sender The sender executing the deletion.
     * @param holder The user to whom the deleted vault belongs.
     * @param arg    The vault number to delete.
     */
    public static void deleteOtherVault(CommandSender sender, String holder, String arg) {
        if (isLocked()) {
            return;
        }
        if (sender.hasPermission(Permission.DELETE)) {
            if (isNumber(arg)) {
                int number;
                try {
                    number = Integer.parseInt(arg);
                    if (number == 0) {
                        PlayerVaults.getInstance().getTL().mustBeNumber().title().send(sender);
                        return;
                    }
                } catch (NumberFormatException nfe) {
                    PlayerVaults.getInstance().getTL().mustBeNumber().title().send(sender);
                    return;
                }

                int finalNumber = number;
                java.util.concurrent.CompletableFuture.runAsync(() -> {
                    try {
                        VaultManager.getInstance().deleteVault(holder, finalNumber);
                        Bukkit.getScheduler().runTask(PlayerVaults.getInstance(),
                                () -> PlayerVaults.getInstance().getTL().deleteOtherVault().title().with(KEY_VAULT, arg)
                                        .with(KEY_PLAYER, holder).send(sender));
                    } catch (StorageException e) {
                        Bukkit.getScheduler().runTask(PlayerVaults.getInstance(), () -> {
                            PlayerVaults.getInstance().getTL().storageSaveError().title().send(sender);
                            PlayerVaults.getInstance().getLogger().severe(
                                    String.format("Error deleting vault %d for %s: %s", finalNumber, holder,
                                            e.getMessage()));
                        });
                    }
                });
            } else {
                PlayerVaults.getInstance().getTL().mustBeNumber().title().send(sender);
            }
        } else {
            PlayerVaults.getInstance().getTL().noPerms().title().send(sender);
        }
    }

    /**
     * Delete all of a player's vaults
     *
     * @param sender The sender executing the deletion.
     * @param holder The user to whom the deleted vault belongs.
     */
    public static void deleteOtherAllVaults(CommandSender sender, String holder) {
        if (isLocked() || holder == null) {
            return;
        }

        if (sender.hasPermission(Permission.DELETE_ALL)) {
            java.util.concurrent.CompletableFuture.runAsync(() -> {
                try {
                    VaultManager.getInstance().deleteAllVaults(holder);
                    Bukkit.getScheduler().runTask(PlayerVaults.getInstance(), () -> {
                        Logger.info(String.format("%s deleted ALL vaults belonging to %s", sender.getName(), holder));
                        PlayerVaults.getInstance().getTL().deleteOtherVaultAll().title().with(KEY_PLAYER, holder)
                                .send(sender);
                    });
                } catch (StorageException e) {
                    Bukkit.getScheduler().runTask(PlayerVaults.getInstance(), () -> {
                        PlayerVaults.getInstance().getTL().storageSaveError().title().send(sender);
                        PlayerVaults.getInstance().getLogger()
                                .severe(String.format("Error deleting all vaults for %s: %s", holder, e.getMessage()));
                    });
                }
            });
        } else {
            PlayerVaults.getInstance().getTL().noPerms().title().send(sender);
        }
    }

    private static boolean isNumber(String check) {
        try {
            Integer.parseInt(check);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private record PlayerCount(int count, Instant time) {
    }

    private static Map<UUID, PlayerCount> countCache = new ConcurrentHashMap<>();

    private static final int SECONDS_TO_LIVE = 2;

    public static int countVaults(Player player) {
        UUID uuid = player.getUniqueId();
        PlayerCount count = countCache.get(uuid);
        if (count != null && count.time().isAfter(Instant.now().plus(SECONDS_TO_LIVE, ChronoUnit.SECONDS))) {
            return count.count;
        }
        int vaultCount = 0;
        for (int x = 1; x <= PlayerVaults.getInstance().getMaxVaultAmountPermTest(); x++) {
            if (player.hasPermission(Permission.amount(x))) {
                vaultCount = x;
            }
        }
        PlayerCount newCount = new PlayerCount(vaultCount, Instant.now());
        countCache.put(uuid, newCount);
        PlayerVaults.getInstance().getServer().getScheduler().runTaskLater(PlayerVaults.getInstance(), () -> {
            if (countCache.get(uuid) == newCount) {
                countCache.remove(uuid); // Do a lil cleanup to avoid the world's smallest memory leak
            }
        }, 20 * SECONDS_TO_LIVE + 1);
        return vaultCount;
    }
}
