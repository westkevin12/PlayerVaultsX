package com.drtshock.playervaults.listeners;

import com.drtshock.playervaults.vaultmanagement.VaultOperations;
import com.drtshock.playervaults.vaultmanagement.VaultSelector;
import com.drtshock.playervaults.vaultmanagement.SearchPrompt;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

public class SelectorListener implements Listener {

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        Inventory topInv = event.getView().getTopInventory();
        if (!(topInv.getHolder() instanceof VaultSelector selector)) {
            return;
        }

        event.setCancelled(true);

        Inventory clickedInv = event.getClickedInventory();
        if (clickedInv != topInv) {
            return;
        }

        ItemStack item = event.getCurrentItem();
        if (item == null || item.getType() == Material.AIR) {
            return;
        }

        if (item.getType() == Material.ARROW) {
            handleNavigation(player, selector, event.getSlot());
            return;
        }

        if (item.getType() == Material.COMPASS) {
            handleSearchPrompt(player);
            return;
        }

        if (item.hasItemMeta()) {
            var pdc = item.getItemMeta().getPersistentDataContainer();
            @Nullable PersistentDataType<Integer, Integer> intType = PersistentDataType.INTEGER;
            Integer vaultNum = intType != null ? pdc.get(VaultSelector.VAULT_ID_KEY, intType) : null;
            if (vaultNum != null) {
                player.closeInventory();
                player.getScheduler().run(com.drtshock.playervaults.PlayerVaults.getInstance(), task ->
                        VaultOperations.openOwnVault(player, String.valueOf(vaultNum)), null);
                playSound(player, Sound.UI_BUTTON_CLICK);
            }
        }
    }

    private void handleNavigation(Player player, VaultSelector selector, int slot) {
        if (slot == 45) { // Prev
            VaultSelector.openSelector(player, selector.getPage() - 1);
            playSound(player, Sound.UI_BUTTON_CLICK);
        } else if (slot == 53) { // Next
            VaultSelector.openSelector(player, selector.getPage() + 1);
            playSound(player, Sound.UI_BUTTON_CLICK);
        }
    }

    private void handleSearchPrompt(Player player) {
        player.closeInventory();

        @SuppressWarnings("removal")
        org.bukkit.conversations.ConversationFactory factory = new org.bukkit.conversations.ConversationFactory(com.drtshock.playervaults.PlayerVaults.getInstance());
        factory.withModality(true)
                .withFirstPrompt(new SearchPrompt())
                .withLocalEcho(false)
                .buildConversation(player)
                .begin();

        playSound(player, Sound.UI_BUTTON_CLICK);
    }

    private void playSound(Player player, Sound sound) {
        if (sound != null) {
            player.playSound(player.getLocation(), sound, 1, 1);
        }
    }
}
