package com.drtshock.playervaults.vaultmanagement;

import com.drtshock.playervaults.PlayerVaults;
import dev.kitteh.cardboardbox.CardboardBox;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.logging.Level;
import java.util.stream.Collectors;

public class CardboardBoxSerialization {
    private record BadData(String message, String data) {
    }

    public static String toStorage(Inventory inventory, String target) {
        try {
            return Base64.getEncoder().encodeToString(writeInventory(inventory.getContents()));
        } catch (Exception e) {
            throw PlayerVaults.getInstance()
                    .addException(new IllegalStateException("Failed to save items for " + target, e));
        }
    }

    private static ItemStack readSingleItemBytes(byte[] itemBytes, List<BadData> exceptional) throws Exception {
        try {
            return ItemStack.deserializeBytes(itemBytes);
        } catch (Throwable t1) {
            try {
                return CardboardBox.deserializeItem(itemBytes);
            } catch (Exception e) {
                if (e.getMessage() != null && e.getMessage().startsWith("Cardboard Box")) {
                    throw e;
                }
                exceptional.add(new BadData(e.getMessage(), Base64.getEncoder().encodeToString(itemBytes)));
                return new ItemStack(Material.AIR);
            }
        }
    }

    public static ItemStack[] fromStorage(String data, String target) {
        if (data == null || data.isEmpty()) {
            ItemStack[] i = new ItemStack[6 * 9];
            for (int x = 0; x < i.length; x++) {
                i[x] = new ItemStack(Material.AIR);
            }
            return i;
        }

        try {
            DataInputStream input = new DataInputStream(new ByteArrayInputStream(Base64.getMimeDecoder().decode(data)));
            ItemStack[] contents = new ItemStack[input.readInt()];
            List<BadData> exceptional = new ArrayList<>();
            for (int i = 0; i < contents.length; i++) {
                int len = input.readInt();
                if (len == 0) {
                    contents[i] = new ItemStack(Material.AIR);
                    continue;
                }
                byte[] itemBytes = new byte[len];
                input.readFully(itemBytes);
                contents[i] = readSingleItemBytes(itemBytes, exceptional);
            }
            if (!exceptional.isEmpty()) {
                String output = exceptional.stream().map(e -> e.message + "\n" + e.data)
                        .collect(Collectors.joining("\n"));
                PlayerVaults.getInstance()
                        .addException(new IllegalStateException("Failed to load items for " + target + "\n" + output));
                PlayerVaults.getInstance().getLogger().log(Level.SEVERE, "Failed to load items for " + target);
                PlayerVaults.getInstance().getLogger().log(Level.SEVERE, "Items:\n" + output);
            }
            return contents;
        } catch (Exception e) {
            PlayerVaults.getInstance()
                    .addException(new IllegalStateException("Failed to load items for " + target + "\n" + data, e));
            PlayerVaults.getInstance().getLogger().log(Level.SEVERE, "Failed to load items for " + target, e);
            PlayerVaults.getInstance().getLogger().log(Level.SEVERE, "Data: " + data);
            return null;
        }
    }

    public static byte[] writeInventory(ItemStack[] contents) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(contents.length);
        for (ItemStack content : contents) {
            byte[] item;
            if (content == null || content.getType() == Material.AIR) {
                item = new byte[0];
            } else {
                try {
                    item = content.serializeAsBytes();
                } catch (Throwable t) {
                    item = CardboardBox.serializeItem(content);
                }
            }
            out.writeInt(item.length);
            if (item.length > 0) {
                out.write(item);
            }
        }
        out.close();
        return bytes.toByteArray();
    }

    public static String serializeItem(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) return null;
        try {
            byte[] bytes = item.serializeAsBytes();
            return Base64.getEncoder().encodeToString(bytes);
        } catch (Throwable t) {
            try {
                byte[] bytes = CardboardBox.serializeItem(item);
                return Base64.getEncoder().encodeToString(bytes);
            } catch (Exception e) {
                PlayerVaults.getInstance().getLogger().log(Level.SEVERE, "Failed to serialize item", e);
                return null;
            }
        }
    }

    public static ItemStack deserializeItem(String data) {
        if (data == null || data.isEmpty())
            return null;
        try {
            byte[] bytes = Base64.getMimeDecoder().decode(data);
            try {
                return ItemStack.deserializeBytes(bytes);
            } catch (Throwable t) {
                return CardboardBox.deserializeItem(bytes);
            }
        } catch (Exception e) {
            PlayerVaults.getInstance().getLogger().log(Level.SEVERE, "Failed to deserialize item", e);
            return new ItemStack(Material.AIR);
        }
    }
}
