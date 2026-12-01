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

package com.drtshock.playervaults.commands;

import com.drtshock.playervaults.PlayerVaults;
import com.drtshock.playervaults.util.Permission;
import com.drtshock.playervaults.vaultmanagement.VaultManager;
import com.drtshock.playervaults.vaultmanagement.VaultOperations;
// unused
import com.drtshock.playervaults.storage.StorageException;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Set;

public class VaultCommand implements CommandExecutor {
    private static final String HOLDER_PLAYER = "player";
    private final PlayerVaults plugin;

    public VaultCommand(PlayerVaults plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (VaultOperations.isLocked()) {
            this.plugin.getTL().locked().title().send(sender);
            return true;
        }

        if (!(sender instanceof Player player)) {
            this.plugin.getTL().playerOnly().title().send(sender);
            return true;
        }

        if (PlayerVaults.getInstance().getInVault().containsKey(player.getUniqueId().toString())) {
            if (player.getOpenInventory() != null && player.getOpenInventory().getTopInventory() != null
                    && player.getOpenInventory().getTopInventory().getHolder() instanceof com.drtshock.playervaults.vaultmanagement.VaultHolder) {
                return true;
            }
            PlayerVaults.getInstance().getInVault().remove(player.getUniqueId().toString());
        }

        if (args.length >= 2 && args[0].equalsIgnoreCase("search")) {
            return handleSearchCommand(player, sender, args);
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("icon")) {
            return handleIconCommand(player, sender, args);
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("unlock")) {
            return handleUnlockCommand(player, sender, args);
        }

        if (args.length == 1 && (args[0].equalsIgnoreCase("menu") || args[0].equalsIgnoreCase("selector")
                || args[0].equalsIgnoreCase("ui") || args[0].equalsIgnoreCase("gui"))) {
            if (!player.hasPermission(Permission.COMMANDS_SELECTOR)) {
                this.plugin.getTL().noPerms().title().send(sender);
                return true;
            }
            com.drtshock.playervaults.vaultmanagement.VaultSelector.openSelector(player, 1);
            return true;
        }

        return handleArgsByLength(player, sender, args);
    }

    private boolean handleSearchCommand(Player player, CommandSender sender, String[] args) {
        if (!player.hasPermission(Permission.COMMANDS_SEARCH)) {
            this.plugin.getTL().noPerms().title().send(sender);
            return true;
        }
        String query = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
        com.drtshock.playervaults.vaultmanagement.VaultSearcher.search(player, query);
        return true;
    }

    private boolean handleIconCommand(Player player, CommandSender sender, String[] args) {
        if (!player.hasPermission(Permission.COMMANDS_ICON)) {
            this.plugin.getTL().noPerms().title().send(sender);
            return true;
        }
        int vaultNum;
        try {
            vaultNum = Integer.parseInt(args[1]);
        } catch (NumberFormatException _) {
            this.plugin.getTL().mustBeNumber().title().send(sender);
            return true;
        }

        org.bukkit.inventory.ItemStack item = player.getInventory().getItemInMainHand();
        VaultManager.getInstance().setVaultIcon(player.getUniqueId().toString(), vaultNum, item);
        com.drtshock.playervaults.util.ComponentDispatcher.send(player, net.kyori.adventure.text.Component
                .text("Vault icon updated.").color(net.kyori.adventure.text.format.NamedTextColor.GREEN));
        return true;
    }

    private boolean handleUnlockCommand(Player player, CommandSender sender, String[] args) {
        if (!player.hasPermission(Permission.ADMIN)) {
            this.plugin.getTL().noPerms().title().send(sender);
            return true;
        }
        int vaultNum;
        try {
            vaultNum = Integer.parseInt(args[2]);
        } catch (NumberFormatException _) {
            this.plugin.getTL().mustBeNumber().title().send(sender);
            return true;
        }

        OfflinePlayer targetPlayer = VaultOperations.getTargetPlayer(args[1]);
        if (targetPlayer == null || !targetPlayer.hasPlayedBefore()) {
            this.plugin.getTL().noOwnerFound().title().with(HOLDER_PLAYER, args[1]).send(sender);
            return true;
        }

        String scope = "global";
        if (targetPlayer.isOnline()) {
            scope = VaultManager.getInstance().resolveScope(targetPlayer.getPlayer());
        }

        VaultManager.getInstance().forceUnlock(targetPlayer.getUniqueId(), vaultNum, scope);

        com.drtshock.playervaults.util.ComponentDispatcher.send(player, net.kyori.adventure.text.Component
                .text("Vault unlocked (scope: " + scope + ").")
                .color(net.kyori.adventure.text.format.NamedTextColor.GREEN));
        return true;
    }

    private boolean handleArgsByLength(Player player, CommandSender sender, String[] args) {
        switch (args.length) {
            case 1 -> VaultOperations.openOwnVault(player, args[0], true);
            case 2 -> handleTwoArgs(player, sender, args);
            case 3 -> handleThreeArgs(player, sender, args);
            default -> this.plugin.getTL().help().title().send(sender);
        }
        return true;
    }

    private void handleTwoArgs(Player player, CommandSender sender, String[] args) {
        if (!player.hasPermission(Permission.ADMIN)) {
            this.plugin.getTL().noPerms().title().send(sender);
            return;
        }

        if ("list".equals(args[1])) {
            handleListVaults(sender, args[0]);
            return;
        }

        try {
            Integer.parseInt(args[1]);
        } catch (NumberFormatException _) {
            this.plugin.getTL().mustBeNumber().title().send(sender);
            return;
        }

        OfflinePlayer targetPlayer = VaultOperations.getTargetPlayer(args[0]);
        if (targetPlayer == null || !targetPlayer.hasPlayedBefore()) {
            this.plugin.getTL().noOwnerFound().title().with(HOLDER_PLAYER, args[0]).send(sender);
            return;
        }
        String target = targetPlayer.getUniqueId().toString();
        VaultOperations.openOtherVault(player, target, args[1]);
    }

    private void handleListVaults(CommandSender sender, String targetName) {
        OfflinePlayer targetPlayer = VaultOperations.getTargetPlayer(targetName);
        if (targetPlayer == null || !targetPlayer.hasPlayedBefore()) {
            this.plugin.getTL().noOwnerFound().title().with(HOLDER_PLAYER, targetName).send(sender);
            return;
        }
        String target = targetPlayer.getUniqueId().toString();
        try {
            Set<Integer> vaults = VaultManager.getInstance().getVaultNumbers(target);
            if (vaults.isEmpty()) {
                this.plugin.getTL().vaultDoesNotExist().title().send(sender);
            } else {
                StringBuilder sb = new StringBuilder();
                for (Integer vaultNum : vaults) {
                    sb.append(vaultNum).append(" ");
                }

                this.plugin.getTL().existingVaults().title().with(HOLDER_PLAYER, targetName)
                        .with("vault", sb.toString().trim()).send(sender);
            }
        } catch (StorageException e) {
            this.plugin.getTL().storageLoadError().title().send(sender);
            PlayerVaults.getInstance().getLogger().severe(String.format(
                    "Error getting vault numbers for %s: %s", targetPlayer.getName(), e.getMessage()));
        }
    }

    private void handleThreeArgs(Player player, CommandSender sender, String[] args) {
        if (!player.hasPermission(Permission.ADMIN)) {
            this.plugin.getTL().noPerms().title().send(sender);
            return;
        }
        String flag = args[2];
        boolean readOnly = flag.equalsIgnoreCase("-r") || flag.equalsIgnoreCase("-i")
                || flag.equalsIgnoreCase("inspect");

        if (!readOnly) {
            this.plugin.getTL().help().title().send(sender);
            return;
        }

        try {
            Integer.parseInt(args[1]);
        } catch (NumberFormatException _) {
            this.plugin.getTL().mustBeNumber().title().send(sender);
            return;
        }

        OfflinePlayer targetPlayer = VaultOperations.getTargetPlayer(args[0]);
        if (targetPlayer == null || !targetPlayer.hasPlayedBefore()) {
            this.plugin.getTL().noOwnerFound().title().with(HOLDER_PLAYER, args[0]).send(sender);
            return;
        }
        String target = targetPlayer.getUniqueId().toString();
        VaultOperations.openOtherVault(player, target, args[1], true, true);
    }
}
