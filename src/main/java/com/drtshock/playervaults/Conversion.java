/*
 * PlayerVaultsX
 * Copyright (C) 2013 Trent Hensler
 *
 * This program is free software: you can redistribute and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY OR FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.drtshock.playervaults;

import com.drtshock.playervaults.vaultmanagement.CardboardBoxSerialization;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.configuration.serialization.ConfigurationSerialization;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.JSONValue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Logger;

class Conversion {

    private static final String OLD_VAULTS_DATA = "oldVaultsData";

    private Conversion() {
        // Private constructor for utility class
    }

    /**
     * Fancy JSON serialization mostly by evilmidget38.
     *
     * @author evilmidget38, gomeow
     */
    static class OldestSerialization {

        private OldestSerialization() {
            // Private constructor for utility class
        }

        private static Map<String, Object> toMap(JSONObject object) {
            Map<String, Object> map = new HashMap<>();

            // Weird case of bad meta causing null map to be passed here.
            if (object == null) {
                return map;
            }

            for (Object entryObj : object.entrySet()) {
                if (entryObj instanceof Entry<?, ?> entry) {
                    map.put(String.valueOf(entry.getKey()), fromJson(entry.getValue()));
                }
            }
            return map;
        }

        private static Object fromJson(Object json) {
            if (json == null) {
                return null;
            } else if (json instanceof JSONObject jsonObject) {
                return toMap(jsonObject);
            } else if (json instanceof JSONArray jsonArray) {
                return toList(jsonArray);
            } else {
                return json;
            }
        }

        private static List<Object> toList(JSONArray array) {
            List<Object> list = new ArrayList<>();
            for (Object value : array) {
                list.add(fromJson(value));
            }
            return list;
        }

        private static ItemStack[] getItems(List<String> stringItems) {
            List<ItemStack> contents = new ArrayList<>();
            for (String piece : stringItems) {
                if (piece.equalsIgnoreCase("null")) {
                    contents.add(null);
                } else {
                    ItemStack item = (ItemStack) deserialize(toMap((JSONObject) JSONValue.parse(piece)));
                    contents.add(item);
                }
            }
            ItemStack[] items = new ItemStack[contents.size()];
            for (int x = 0; x < contents.size(); x++) {
                items[x] = contents.get(x);
            }
            return items;
        }

        @SuppressWarnings("unchecked")
        private static Object deserialize(Map<String, Object> map) {
            for (Entry<String, Object> entry : map.entrySet()) {
                if (entry.getValue() instanceof Map) {
                    entry.setValue(deserialize((Map<String, Object>) entry.getValue()));
                } else if (entry.getValue() instanceof Iterable) {
                    entry.setValue(convertIterable((Iterable<?>) entry.getValue()));
                } else if (entry.getValue() instanceof Number number) {
                    entry.setValue(convertNumber(number));
                }
            }
            return map.containsKey(ConfigurationSerialization.SERIALIZED_TYPE_KEY)
                    ? ConfigurationSerialization.deserializeObject(map)
                    : map;
        }

        @SuppressWarnings("unchecked")
        private static List<?> convertIterable(Iterable<?> iterable) {
            List<Object> newList = new ArrayList<>();
            for (Object object : iterable) {
                if (object instanceof Map) {
                    object = deserialize((Map<String, Object>) object);
                } else if (object instanceof List) {
                    object = convertIterable((Iterable<?>) object);
                } else if (object instanceof Number number) {
                    object = convertNumber(number);
                }
                newList.add(object);
            }
            return newList;
        }

        private static Number convertNumber(Number number) {
            if (number instanceof Long longObj) {
                if (longObj == longObj.intValue()) {
                    return longObj.intValue();
                }
            }
            return number;
        }
    }

    static void convert(PlayerVaults plugin) {
        Logger logger = plugin.getLogger();

        File newDir = plugin.getVaultData();
        File oldVaults = plugin.getDataFolder().toPath().resolve("base64vaults").toFile();
        File reallyOldVaults = plugin.getDataFolder().toPath().resolve("uuidvaults").toFile();

        if (newDir.exists()) {
            plugin.getDataFolder().toPath().resolve(OLD_VAULTS_DATA).toFile().mkdirs();
            if (oldVaults.exists()) {
                try {
                    Files.move(oldVaults.toPath(),
                            plugin.getDataFolder().toPath().resolve(OLD_VAULTS_DATA).resolve("base64vaults"));
                } catch (IOException e) {
                    plugin.getLogger().warning("Failed to move old vaults dir: " + e.getMessage());
                }
            }
            if (reallyOldVaults.exists()) {
                try {
                    Files.move(reallyOldVaults.toPath(),
                            plugin.getDataFolder().toPath().resolve(OLD_VAULTS_DATA).resolve("uuidvaults"));
                } catch (IOException e) {
                    plugin.getLogger().warning("Failed to move old vaults dir: " + e.getMessage());
                }
            }
            return;
        }

        newDir.mkdirs();

        File oldDir;
        boolean recent;
        if (oldVaults.exists() && oldVaults.isDirectory()) {
            logger.info("********** Starting data storage conversion **********");
            logger.info("This might take a while and might say \"unable to resolve\"");
            logger.info(() -> oldVaults + " will remain as a backup.");
            logger.warning(
                    "WARNING: Conversion to new format may result in loss of custom NBT data. Please verify your vaults after conversion.");
            recent = true;
            oldDir = oldVaults;
        } else if (reallyOldVaults.exists() && reallyOldVaults.isDirectory()) {
            logger.info("********** Starting data storage conversion **********");
            logger.info("This might take a while and might say \"unable to resolve\"");
            logger.info(() -> reallyOldVaults + " will remain as a backup.");
            logger.warning(
                    "WARNING: Conversion to new format may result in loss of custom NBT data. Please verify your vaults after conversion.");
            recent = false;
            oldDir = reallyOldVaults;
        } else {
            logger.info("No old vaults found to convert to new format. :)");
            return;
        }

        int players = 0;
        int vaults = 0;
        int failed = 0;
        File[] files = oldDir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isDirectory() || !file.getName().endsWith(".yml")) {
                    continue; // backups folder.
                }

                FileConfiguration uuidFile = YamlConfiguration.loadConfiguration(file);
                String stringUUID = file.getName().replace(".yml", "");

                for (String key : uuidFile.getKeys(false)) {
                    if (!key.startsWith("vault")) {
                        continue;
                    }

                    int vaultNumber = Integer.parseInt(key.replace("vault", ""));

                    try {
                        ItemStack[] contents;
                        if (recent) {
                            String data = uuidFile.getString(key);
                            ByteArrayInputStream inputStream = new ByteArrayInputStream(Base64.getMimeDecoder().decode(data));
                            @SuppressWarnings("deprecation")
                            BukkitObjectInputStream dataInput = new BukkitObjectInputStream(inputStream);
                            contents = new ItemStack[dataInput.readInt()];
                            // Read the serialized inventory
                            for (int i = 0; i < contents.length; i++) {
                                contents[i] = (ItemStack) dataInput.readObject();
                            }
                            dataInput.close();
                        } else {
                            ConfigurationSection section = uuidFile.getConfigurationSection(key);
                            List<String> data = new ArrayList<>();
                            if (section != null) {
                                for (String s : section.getKeys(false)) {
                                    String value = section.getString(s);
                                    data.add(value);
                                }
                            }
                            contents = OldestSerialization.getItems(data);
                        }
                        String newData = Base64.getEncoder().encodeToString(CardboardBoxSerialization.writeInventory(contents));
                        uuidFile.set(key, newData);
                        vaults++;
                    } catch (Exception _) {
                        logger.severe("Failed to parse vault " + vaultNumber + " for " + stringUUID);
                        failed++;
                    }
                }
                try {
                    uuidFile.save(newDir.toPath().resolve(file.getName()).toFile());
                } catch (IOException _) {
                    logger.severe("Failed to save new file " + file.getName());
                }

                players++;
            }
        }

        if (logger.isLoggable(java.util.logging.Level.INFO)) {
            logger.info(String.format("Converted %d vaults for %d players to new storage. %d failed to convert", vaults,
                    players, failed));
        }
    }
}
