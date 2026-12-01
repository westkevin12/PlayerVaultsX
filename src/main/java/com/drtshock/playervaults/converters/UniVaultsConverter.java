package com.drtshock.playervaults.converters;

import com.drtshock.playervaults.PlayerVaults;
import com.drtshock.playervaults.vaultmanagement.VaultManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public class UniVaultsConverter implements Converter {
    @Override
    public Object run(CommandSender sender) {
        PlayerVaults plugin = PlayerVaults.getInstance();
        VaultManager vaultManager = VaultManager.getInstance();

        AtomicInteger counter = new AtomicInteger(0);

        Path vaultsPath = PlayerVaults.getInstance().getDataFolder().toPath().resolve("vaults");
        if (Files.exists(vaultsPath)) {
            Pattern pattern = Pattern.compile("([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})-vault-(\\d+)");
            try (Stream<Path> stream = Files.list(vaultsPath)) {
                stream.forEach(p -> processVaultPath(p, pattern, vaultManager, plugin, counter));
            } catch (IOException e) {
                plugin.getLogger().log(Level.WARNING, "Failed to list UniVaults directory", e);
            }
            try {
                Files.move(vaultsPath, PlayerVaults.getInstance().getDataFolder().toPath().resolve("oldUniVaults"));
            } catch (IOException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to move old UniVaults file", e);
            }
        }

        return counter.get();
    }

    private void processVaultPath(Path p, Pattern pattern, VaultManager vaultManager, PlayerVaults plugin, AtomicInteger counter) {
        Matcher matcher = pattern.matcher(p.getFileName().toString());
        if (!matcher.find()) {
            return;
        }
        String uuid = matcher.group(1);
        int id = Integer.parseInt(matcher.group(2));
        try {
            String b64 = Files.readString(p);
            ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(Base64.getMimeDecoder().decode(b64));
            @SuppressWarnings("deprecation")
            BukkitObjectInputStream bukkitObjectInputStream = new BukkitObjectInputStream(byteArrayInputStream);
            try (bukkitObjectInputStream) {
                ItemStack[] items = (ItemStack[]) bukkitObjectInputStream.readObject();
                if (isCursed(items)) {
                    items = Arrays.copyOfRange(items, 0, items.length - 9);
                }
                Inventory inventory = Bukkit.createInventory(null, items.length % 9 == 0 ? items.length : (6 * 9), net.kyori.adventure.text.Component.text("Converting!"));
                inventory.setContents(items);
                vaultManager.saveVault(inventory, uuid, id);
                counter.incrementAndGet();
            }
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, e, () -> "Failed to read vault " + p.getFileName());
        }
    }

    private boolean isCursed(ItemStack[] items) {
        if (items.length < 9) {
            return false;
        }
        if (items[items.length - 9] == null || (items[items.length - 9].getType() != Material.PAPER && items[items.length - 9].getType() != Material.GRAY_STAINED_GLASS_PANE)) {
            return false;
        }
        for (int i = items.length - 8; i < items.length - 1; i++) {
            if (items[i] == null || items[i].getType() != Material.GRAY_STAINED_GLASS_PANE) {
                return false;
            }
        }
        return items[items.length - 1] != null && (items[items.length - 1].getType() == Material.PAPER || items[items.length - 1].getType() == Material.GRAY_STAINED_GLASS_PANE);
    }

    @Override
    public boolean canConvert() {
        Path vaultsPath = PlayerVaults.getInstance().getDataFolder().toPath().resolve("vaults");
        if (Files.exists(vaultsPath)) {
            try (Stream<Path> stream = Files.list(vaultsPath)) {
                return stream.anyMatch(p -> p.getFileName().toString().matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}-vault-\\d+"));
            } catch (IOException _) {
                return false;
            }
        }
        return false;
    }

    @Override
    public String getName() {
        return "UniVaults";
    }
}
