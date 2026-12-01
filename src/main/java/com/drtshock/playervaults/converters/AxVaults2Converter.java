/*
 * PlayerVaultsX
 * Copyright (C) 2013 Trent Hensler, turt2live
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

package com.drtshock.playervaults.converters;

import com.drtshock.playervaults.PlayerVaults;
import com.drtshock.playervaults.vaultmanagement.VaultManager;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;

public class AxVaults2Converter implements Converter {

    @Override
    public Object run(CommandSender sender) {
        PlayerVaults plugin = PlayerVaults.getInstance();
        VaultManager vaultManager = VaultManager.getInstance();

        Plugin axVaultsPlugin = plugin.getServer().getPluginManager().getPlugin("AxVaults");
        Object database;
        Object serializer;

        Set<String> uuids = new HashSet<>();

        if (axVaultsPlugin == null) {
            plugin.getLogger().warning("AxVaults not running. Need it to convert.");
            return -1;
        }
        try {
            Class<?> pluginClass = Class.forName("com.artillexstudios.axvaults.AxVaults");
            Class<?> databaseClass = Class.forName("com.artillexstudios.axvaults.database.Database");
            Class<?> serializerClass = Class.forName("com.artillexstudios.axvaults.libs.axapi.serializers.impl.ItemArraySerializer");

            MethodHandles.Lookup lookup = MethodHandles.publicLookup();

            MethodType typeGetDatabase = MethodType.methodType(databaseClass);
            MethodHandle getDataStorage = lookup.findStatic(pluginClass, "getDatabase", typeGetDatabase);

            MethodType typeDeserialize = MethodType.methodType(ItemStack[].class, byte[].class);
            MethodHandle deserialize = lookup.findVirtual(serializerClass, "deserialize", typeDeserialize);

            database = getDataStorage.invoke();
            serializer = serializerClass.getConstructor().newInstance();

            Object conn = extractConnection(database);

            MethodType typePrepareStatement = MethodType.methodType(PreparedStatement.class, String.class);
            MethodHandle prepareStatement = lookup.findVirtual(conn.getClass(), "prepareStatement", typePrepareStatement);

            try (PreparedStatement statement = (PreparedStatement) prepareStatement.invoke(conn, "SELECT * FROM axvaults_data ORDER BY uuid ASC");
                 ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    processResultSetRow(resultSet, uuids, deserialize, serializer, vaultManager, plugin);
                }
            }

        } catch (Throwable e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to convert vaults", e);
            return -1;
        }

        return uuids.size();
    }

    private Object extractConnection(Object database) throws ReflectiveOperationException {
        try {
            Field field = database.getClass().getDeclaredField("conn");
            return field.get(database);
        } catch (NoSuchFieldException | SecurityException _) {
            Field field = database.getClass().getDeclaredField("dataSource");
            Object hik = field.get(database);
            return hik.getClass().getDeclaredMethod("getConnection").invoke(hik);
        }
    }

    private void processResultSetRow(ResultSet resultSet, Set<String> uuids, MethodHandle deserialize, Object serializer, VaultManager vaultManager, PlayerVaults plugin) {
        try {
            int id = resultSet.getInt("id");
            String uuid = resultSet.getString("uuid");
            uuids.add(uuid);
            ItemStack[] items = deserializeStorage(deserialize, serializer, resultSet.getBytes("storage"), id, uuid, plugin);
            if (items.length == 0) {
                return;
            }
            Inventory inventory = Bukkit.createInventory(null, items.length % 9 == 0 ? items.length : (6 * 9), net.kyori.adventure.text.Component.text("Converting!"));
            inventory.setContents(items);
            vaultManager.saveVault(inventory, uuid, id);
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Failed to process vault row", e);
        }
    }

    private ItemStack[] deserializeStorage(MethodHandle deserialize, Object serializer, byte[] storageBytes, int id, String uuid, PlayerVaults plugin) {
        try {
            return (ItemStack[]) deserialize.invoke(serializer, storageBytes);
        } catch (Throwable e) {
            plugin.getLogger().log(Level.WARNING, e, () -> "Failed to load vault " + id + " for " + uuid);
            return new ItemStack[0];
        }
    }

    @Override
    public boolean canConvert() {
        return Bukkit.getServer().getPluginManager().isPluginEnabled("AxVaults");
    }

    @Override
    public String getName() {
        return "AxVaults2";
    }
}
