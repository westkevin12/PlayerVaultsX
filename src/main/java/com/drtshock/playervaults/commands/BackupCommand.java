package com.drtshock.playervaults.commands;

import com.drtshock.playervaults.PlayerVaults;
import com.drtshock.playervaults.tasks.S3Backup;
import com.drtshock.playervaults.util.ComponentDispatcher;
import com.drtshock.playervaults.util.Permission;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

public class BackupCommand implements CommandExecutor {

    private final PlayerVaults plugin;

    public BackupCommand(PlayerVaults plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(Permission.ADMIN)) {
            ComponentDispatcher.send(sender, Component.text("You do not have permission to run this command.").color(NamedTextColor.RED));
            return true;
        }

        if (!plugin.getConf().getStorage().getS3().isEnabled()) {
            ComponentDispatcher.send(sender, Component.text("S3 backups are not enabled in the config.").color(NamedTextColor.RED));
            return true;
        }

        ComponentDispatcher.send(sender, Component.text("Starting asynchronous S3 backup...").color(NamedTextColor.YELLOW));

        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, new S3Backup(plugin));

        return true;
    }
}
