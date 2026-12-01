package com.drtshock.playervaults.serialization;

import com.drtshock.playervaults.vaultmanagement.CardboardBoxSerialization;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockmc.mockmc.MockMCExtension;
import org.mockmc.mockmc.MockMCInject;
import org.mockmc.mockmc.ServerMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("fast")
@ExtendWith(MockMCExtension.class)
class ComplexItemTest {

    @MockMCInject
    private ServerMock server;

    @Test
    @SuppressWarnings("deprecation")
    void testCustomModelDataSerialization() {
        ItemStack item = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta meta = item.getItemMeta();
        meta.setCustomModelData(12345);
        meta.displayName(Component.text("Excalibur"));
        item.setItemMeta(meta);

        Inventory inv = server.createInventory(null, 9);
        inv.setItem(0, item);

        String serialized = CardboardBoxSerialization.toStorage(inv, "testModelData");
        ItemStack[] deserialized = CardboardBoxSerialization.fromStorage(serialized, "testModelData");

        assertNotNull(deserialized);
        ItemStack result = deserialized[0];
        assertNotNull(result);
        assertTrue(result.hasItemMeta());
        assertEquals(12345, result.getItemMeta().getCustomModelData());
        assertEquals(Component.text("Excalibur"), result.getItemMeta().displayName());
    }

    @Test
    void testLegacyLineWrappedBase64Decoding() {
        ItemStack item = new ItemStack(Material.EMERALD, 16);
        Inventory inv = server.createInventory(null, 9);
        inv.setItem(0, item);

        String serialized = CardboardBoxSerialization.toStorage(inv, "testLegacyWrap");
        // Simulate old SnakeYAML Base64Coder.encodeLines() 76-char line wrapping with CRLF/LF
        StringBuilder wrapped = new StringBuilder();
        for (int i = 0; i < serialized.length(); i += 76) {
            wrapped.append(serialized, i, Math.min(i + 76, serialized.length())).append("\r\n");
        }

        ItemStack[] deserialized = CardboardBoxSerialization.fromStorage(wrapped.toString(), "testLegacyWrap");
        assertNotNull(deserialized);
        assertNotNull(deserialized[0]);
        assertEquals(Material.EMERALD, deserialized[0].getType());
        assertEquals(16, deserialized[0].getAmount());
    }

    @Test
    void testComplexMetaSerialization() {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        Component scrollName = Component.text("Ancient Scroll", NamedTextColor.GOLD);
        var lore = List.of(
                Component.text("A mysterious scroll", NamedTextColor.GRAY),
                Component.text("found in the ruins.", NamedTextColor.GRAY)
        );
        meta.displayName(scrollName);
        meta.lore(lore);
        meta.addEnchant(Enchantment.UNBREAKING, 10, true); // Unsafe enchantment support
        item.setItemMeta(meta);

        Inventory inv = server.createInventory(null, 9);
        inv.setItem(0, item);

        String serialized = CardboardBoxSerialization.toStorage(inv, "testComplexMeta");
        ItemStack[] deserialized = CardboardBoxSerialization.fromStorage(serialized, "testComplexMeta");

        assertNotNull(deserialized);
        ItemStack result = deserialized[0];
        assertNotNull(result.getItemMeta());
        assertEquals(scrollName, result.getItemMeta().displayName());
        assertEquals(2, result.getItemMeta().lore().size());
        assertEquals(10, result.getItemMeta().getEnchantLevel(Enchantment.UNBREAKING));
    }
}
