package com.drtshock.playervaults.vaultmanagement;

import com.drtshock.playervaults.PlayerVaults;
import com.drtshock.playervaults.util.ComponentDispatcher;
import com.drtshock.playervaults.util.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class VaultSearcher {

    public record SearchResult(int vaultNumber, ItemStack item, int originalSlot) {
    }

    // NBT key to store context on the display item
    public static final @NonNull NamespacedKey VAULT_NUMBER_KEY = new NamespacedKey(PlayerVaults.getInstance(),
            "search_vault_number");

    public static void search(Player player, String query) {
        ComponentDispatcher.send(player,
                Component.text("Searching vaults for '" + query + "'...").color(NamedTextColor.GRAY));

        String scope = VaultManager.getInstance().resolveScope(player);
        java.util.UUID playerUuid = player.getUniqueId();
        PlayerVaults.getInstance().getServer().getScheduler().runTaskAsynchronously(PlayerVaults.getInstance(), () -> {
            try {
                Set<Integer> vaultNumbers = VaultManager.getInstance().getVaultNumbers(playerUuid.toString(), scope);
                java.util.Map<Integer, String> vaultsData = VaultManager.getInstance().getStorage()
                        .loadVaults(playerUuid, vaultNumbers, scope);

                player.getScheduler().run(PlayerVaults.getInstance(), task -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    try {
                        List<ItemStack> matches = new ArrayList<>();
                        String lowerQuery = query.toLowerCase();

                        for (java.util.Map.Entry<Integer, String> entry : vaultsData.entrySet()) {
                            int number = entry.getKey();
                            String data = entry.getValue();
                            if (data == null)
                                continue;
                            try {
                                ItemStack[] contents = CardboardBoxSerialization.fromStorage(data,
                                        playerUuid.toString());
                                if (contents != null) {
                                    for (ItemStack item : contents) {
                                        if (item != null && item.getType() != Material.AIR
                                                && matchesItem(item, lowerQuery)) {
                                            ItemStack displayItem = item.clone();
                                            ItemMeta meta = displayItem.getItemMeta();
                                            if (meta != null) {
                                                List<Component> lore = meta.lore();
                                                if (lore == null)
                                                    lore = new ArrayList<>();
                                                lore.add(Component.empty());
                                                lore.add(Component.text("Found in Vault #" + number)
                                                        .color(NamedTextColor.GOLD));
                                                meta.lore(lore);
                                                meta.getPersistentDataContainer().set(VAULT_NUMBER_KEY,
                                                        PersistentDataType.INTEGER, number);
                                                displayItem.setItemMeta(meta);
                                                matches.add(displayItem);
                                            }
                                        }
                                    }
                                }
                            } catch (Throwable t) {
                                Logger.warn("Error deserializing vault " + number + " during search: " + t.getMessage());
                            }
                        }

                        openSearchGUI(player, matches, query);
                    } catch (Throwable t) {
                        Logger.severe("Critical error building search results for " + player.getName() + ": " + t);
                        PlayerVaults.getInstance().getLogger().log(java.util.logging.Level.SEVERE,
                                "Search GUI failure", t);
                        ComponentDispatcher.send(player,
                                Component.text("An error occurred while searching.").color(NamedTextColor.RED));
                    }
                }, null);

            } catch (Throwable t) {
                Logger.severe("Critical error during search for " + player.getName() + ": " + t.getMessage());
                PlayerVaults.getInstance().getLogger().log(java.util.logging.Level.SEVERE, "Search fetch failure", t);
                player.getScheduler().run(PlayerVaults.getInstance(), task -> {
                    if (player.isOnline()) {
                        ComponentDispatcher.send(player,
                                Component.text("An error occurred while searching.").color(NamedTextColor.RED));
                    }
                }, null);
            }
        });
    }

    private static boolean matchesItem(ItemStack item, String query) {
        if (item.getType().name().toLowerCase().contains(query)) {
            return true;
        }
        if (item.hasItemMeta()) {
            ItemMeta meta = item.getItemMeta();
            if (meta.hasDisplayName()) {
                Component nameComp = meta.displayName();
                if (nameComp != null) {
                    String plainName = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(nameComp);
                    if (plainName.toLowerCase().contains(query)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void openSearchGUI(Player player, List<ItemStack> matches, String query) {
        if (matches.isEmpty()) {
            ComponentDispatcher.send(player,
                    Component.text("No items found matching '" + query + "'.").color(NamedTextColor.YELLOW));
            return;
        }

        SearchHolder holder = new SearchHolder();
        @Nullable Inventory inv = Bukkit.createInventory(holder, 54, Component.text("Search: " + query));
        if (inv == null) {
            return;
        }
        holder.setInventory(inv);

        // Simple pagination? Just first 54 items for now.
        int limit = Math.min(matches.size(), 54);
        for (int i = 0; i < limit; i++) {
            inv.setItem(i, matches.get(i));
        }

        player.openInventory(inv);
        ComponentDispatcher.send(player, Component
                .text("Found " + matches.size() + " items. Showing top " + limit + ".").color(NamedTextColor.GREEN));
    }
}
