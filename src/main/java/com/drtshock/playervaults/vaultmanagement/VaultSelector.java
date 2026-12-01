package com.drtshock.playervaults.vaultmanagement;

import com.drtshock.playervaults.PlayerVaults;
import com.drtshock.playervaults.config.file.Config;
import com.drtshock.playervaults.util.ComponentDispatcher;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class VaultSelector implements InventoryHolder {
    private Inventory inventory;
    private final int page;

    public static final @NonNull NamespacedKey VAULT_ID_KEY = new NamespacedKey(PlayerVaults.getInstance(), "selector_vault_id");

    public VaultSelector(int page) {
        this.page = page;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    public static void openSelector(Player player, int page) {
        if (page < 1)
            page = 1;

        final int currentPage = page;
        final UUID playerUuid = player.getUniqueId();
        final String scope = VaultManager.getInstance().resolveScope(player);
        final int maxVaults = PlayerVaults.getInstance().getConf().getMaxVaultAmountPermTest();
        final int vaultsPerPage = 45;
        final int maxPage = (maxVaults / vaultsPerPage) + 1;
        final int start = (currentPage - 1) * vaultsPerPage;

        PlayerVaults.getInstance().getServer().getScheduler().runTaskAsynchronously(PlayerVaults.getInstance(), () -> {
            try {
                // Only storage I/O runs asynchronously
                Set<Integer> vaultNumbers = VaultManager.getInstance().getVaultNumbers(playerUuid.toString(), scope);
                Map<Integer, String> rawIcons = new HashMap<>();
                for (int i = 0; i < vaultsPerPage; i++) {
                    int vaultNum = start + i + 1;
                    if (vaultNum > maxVaults)
                        break;
                    if (vaultNumbers.contains(vaultNum)) {
                        String rawIcon = VaultManager.getInstance().loadVaultIconRaw(playerUuid, vaultNum, scope);
                        if (rawIcon != null && !rawIcon.isEmpty()) {
                            rawIcons.put(vaultNum, rawIcon);
                        }
                    }
                }

                // Build inventory, deserialize icons, check permissions, and open on player's entity thread
                player.getScheduler().run(PlayerVaults.getInstance(), task -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    try {
                        VaultSelector holder = new VaultSelector(currentPage);
                        @Nullable Inventory inv = Bukkit.createInventory(holder, 54,
                                Component.text("Vault Selector - Page " + currentPage));
                        if (inv == null) {
                            return;
                        }
                        holder.setInventory(inv);

                        Config.Storage.Selector selectorConfig = PlayerVaults.getInstance().getConf().getStorage()
                                .getSelector();
                        Material lockedMat = Material.getMaterial(selectorConfig.getLockedIcon());
                        if (lockedMat == null)
                            lockedMat = Material.BARRIER;
                        Material unownedMat = Material.getMaterial(selectorConfig.getUnownedIcon());
                        if (unownedMat == null)
                            unownedMat = Material.MINECART;
                        Material baseMat = Material.getMaterial(selectorConfig.getBaseIcon());
                        if (baseMat == null)
                            baseMat = Material.CHEST;

                        for (int i = 0; i < vaultsPerPage; i++) {
                            int vaultNum = start + i + 1;
                            if (vaultNum > maxVaults)
                                break;

                            ItemStack icon;
                            Component name;
                            List<Component> lore = new ArrayList<>();
                            boolean isLocked = !VaultOperations.checkPerms(player, vaultNum);

                            if (isLocked) {
                                icon = new ItemStack(lockedMat);
                                ItemMeta m = icon.getItemMeta();
                                if (selectorConfig.getLockedModelData() != 0) {
                                    applyCustomModelData(m, selectorConfig.getLockedModelData());
                                }
                                name = Component.text("Vault #" + vaultNum).color(NamedTextColor.RED);
                                lore.add(Component.text("Locked").color(NamedTextColor.GRAY));
                                icon.setItemMeta(m);
                            } else if (vaultNumbers.contains(vaultNum)) {
                                String rawIcon = rawIcons.get(vaultNum);
                                icon = rawIcon != null ? CardboardBoxSerialization.deserializeItem(rawIcon) : null;
                                if (icon == null || icon.getType() == Material.AIR) {
                                    icon = new ItemStack(baseMat);
                                } else {
                                    icon = icon.clone();
                                }
                                ItemMeta m = icon.getItemMeta();
                                name = m.hasDisplayName() ? null
                                        : Component.text("Vault #" + vaultNum).color(NamedTextColor.GREEN);
                                lore.add(Component.text("Click to open").color(NamedTextColor.GRAY));
                                icon.setItemMeta(m);
                            } else {
                                icon = new ItemStack(unownedMat);
                                ItemMeta m = icon.getItemMeta();
                                if (selectorConfig.getUnownedModelData() != 0) {
                                    applyCustomModelData(m, selectorConfig.getUnownedModelData());
                                }
                                name = Component.text("Vault #" + vaultNum).color(NamedTextColor.YELLOW);
                                lore.add(Component.text("Click to create/buy").color(NamedTextColor.GRAY));
                                icon.setItemMeta(m);
                            }

                            ItemMeta meta = icon.getItemMeta();
                            if (name != null) {
                                meta.displayName(name);
                            }

                            if (!lore.isEmpty()) {
                                meta.lore(lore);
                            }

                            meta.getPersistentDataContainer().set(VAULT_ID_KEY, PersistentDataType.INTEGER, vaultNum);
                            icon.setItemMeta(meta);

                            inv.setItem(i, icon);
                        }

                        // Nav buttons
                        if (currentPage > 1) {
                            ItemStack prev = new ItemStack(Material.ARROW);
                            ItemMeta meta = prev.getItemMeta();
                            meta.displayName(Component.text("Previous Page").color(NamedTextColor.YELLOW));
                            prev.setItemMeta(meta);
                            inv.setItem(45, prev);
                        }

                        if (currentPage < maxPage) {
                            ItemStack next = new ItemStack(Material.ARROW);
                            ItemMeta meta = next.getItemMeta();
                            meta.displayName(Component.text("Next Page").color(NamedTextColor.YELLOW));
                            next.setItemMeta(meta);
                            inv.setItem(53, next);
                        }

                        // Search Button (Middle Bottom)
                        if (player.hasPermission("playervaults.commands.search")) {
                            ItemStack search = new ItemStack(Material.COMPASS);
                            ItemMeta sm = search.getItemMeta();
                            sm.displayName(Component.text("Search Vaults").color(NamedTextColor.AQUA));
                            sm.lore(List.of(Component.text("Click to search for items").color(NamedTextColor.GRAY)));
                            search.setItemMeta(sm);
                            inv.setItem(49, search);
                        }

                        player.openInventory(inv);
                    } catch (Throwable t) {
                        PlayerVaults.getInstance().getLogger().log(java.util.logging.Level.SEVERE,
                                "Failed to build/open selector for " + player.getName(), t);
                        ComponentDispatcher.send(player,
                                Component.text("Failed to load selector.").color(NamedTextColor.RED));
                    }
                }, null);

            } catch (Throwable t) {
                PlayerVaults.getInstance().getLogger().log(java.util.logging.Level.SEVERE,
                        "Failed to load selector data for " + player.getName(), t);
                player.getScheduler().run(PlayerVaults.getInstance(), task -> {
                    if (player.isOnline()) {
                        ComponentDispatcher.send(player,
                                Component.text("Failed to load selector.").color(NamedTextColor.RED));
                    }
                }, null);
            }
        });
    }

    private static void applyCustomModelData(ItemMeta meta, int modelData) {
        org.bukkit.inventory.meta.components.CustomModelDataComponent cmd = meta.getCustomModelDataComponent();
        cmd.setFloats(List.of((float) modelData));
        meta.setCustomModelDataComponent(cmd);
    }

    public int getPage() {
        return page;
    }
}
