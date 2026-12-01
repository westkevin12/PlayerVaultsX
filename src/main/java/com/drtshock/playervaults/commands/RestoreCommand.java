package com.drtshock.playervaults.commands;

import com.drtshock.playervaults.PlayerVaults;
import com.drtshock.playervaults.util.ComponentDispatcher;
import com.drtshock.playervaults.util.Permission;
import com.drtshock.playervaults.util.S3Service;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

import java.io.File;
import java.nio.file.Path;
import java.util.List;

public class RestoreCommand implements CommandExecutor {

    private final PlayerVaults plugin;

    public RestoreCommand(PlayerVaults plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(Permission.ADMIN)) {
            ComponentDispatcher.send(sender, Component.text("You do not have permission to run this command.").color(NamedTextColor.RED));
            return true;
        }

        S3Service service = plugin.getS3Service();
        if (service == null || !service.isEnabled()) {
            ComponentDispatcher.send(sender, Component.text("S3 service is not available (check config).").color(NamedTextColor.RED));
            return true;
        }

        if (args.length == 0) {
            ComponentDispatcher.send(sender, Component.text("Usage: /pv restore <list|download> [filename]").color(NamedTextColor.RED));
            return true;
        }

        String sub = args[0].toLowerCase();
        if (sub.equals("list")) {
            plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
                List<String> backups = service.listBackups();
                ComponentDispatcher.send(sender, Component.text("--- S3 Backups (Found " + backups.size() + ") ---").color(NamedTextColor.YELLOW));
                // Show top 10
                backups.stream().limit(10)
                        .forEach(key -> ComponentDispatcher.send(sender, Component.text("- " + key.replace("backups/", "")).color(NamedTextColor.GRAY)));
            });
            return true;
        }

        if (sub.equals("download")) {
            if (args.length < 2) {
                ComponentDispatcher.send(sender, Component.text("Usage: /pv restore download <filename>").color(NamedTextColor.RED));
                return true;
            }
            String filename = args[1];
            // Security check: simple path traversal prevention
            if (filename.contains("..") || filename.contains("/")) {
                ComponentDispatcher.send(sender, Component.text("Invalid filename.").color(NamedTextColor.RED));
                return true;
            }

            String key = "backups/" + filename;

            ComponentDispatcher.send(sender, Component.text("Downloading " + filename + "...").color(NamedTextColor.YELLOW));
            plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
                try {
                    File restoreDir = new File(plugin.getDataFolder(), "restored_backups");
                    if (!restoreDir.exists())
                        restoreDir.mkdirs();

                    Path dest = restoreDir.toPath().resolve(filename);
                    service.downloadBackup(key, dest.toFile());

                    ComponentDispatcher.send(sender, Component.text("Download complete!").color(NamedTextColor.GREEN));
                    ComponentDispatcher.send(sender, Component.text("File saved to: " + dest.toString()).color(NamedTextColor.GREEN));
                    ComponentDispatcher.send(sender, Component.text("NOTE: You must manually unzip this and replace files while the server is OFF to restore data.").color(NamedTextColor.RED));

                } catch (Exception e) {
                    ComponentDispatcher.send(sender, Component.text("Download failed: " + e.getMessage()).color(NamedTextColor.RED));
                    e.printStackTrace();
                }
            });
            return true;
        }

        ComponentDispatcher.send(sender, Component.text("Unknown subcommand. Use list or download.").color(NamedTextColor.RED));
        return true;
    }
}
