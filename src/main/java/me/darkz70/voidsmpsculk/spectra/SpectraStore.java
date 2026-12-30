package me.darkz70.voidsmpsculk.spectra;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Сохранение армий в <world>/voidspectra_army.json.
 * Просто и надёжно: один файл на весь сервер, пишется после мутаций и по таймеру.
 */
public final class SpectraStore {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "voidspectra_army.json";

    public static final Map<UUID, SpectraArmyData> DATA = new HashMap<>();

    private SpectraStore() {}

    public static SpectraArmyData getOrCreate(UUID owner) {
        return DATA.computeIfAbsent(owner, id -> {
            SpectraArmyData d = new SpectraArmyData();
            d.owner = id;
            return d;
        });
    }

    public static SpectraArmyData get(UUID owner) {
        return DATA.get(owner);
    }

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve(FILE_NAME);
    }

    public static synchronized void load(MinecraftServer server) {
        DATA.clear();
        Path p = file(server);
        if (!Files.exists(p)) return;
        try {
            String text = Files.readString(p, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(text).getAsJsonObject();
            JsonObject players = root.has("players") ? root.getAsJsonObject("players") : new JsonObject();
            for (Map.Entry<String, JsonElement> e : players.entrySet()) {
                SpectraArmyData d = fromJson(e.getKey(), e.getValue().getAsJsonObject());
                if (d != null) DATA.put(d.owner, d);
            }
        } catch (Exception ex) {
            System.err.println("[VoidSpectra] failed to load " + FILE_NAME + ": " + ex.getMessage());
        }
    }

    public static synchronized void save(MinecraftServer server) {
        if (server == null) return;
        try {
            JsonObject root = new JsonObject();
            JsonObject players = new JsonObject();
            for (SpectraArmyData d : DATA.values()) {
                players.add(d.owner.toString(), toJson(d));
            }
            root.add("players", players);
            Path p = file(server);
            Files.writeString(p, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            System.err.println("[VoidSpectra] failed to save " + FILE_NAME + ": " + ex.getMessage());
        }
    }

    private static JsonObject toJson(SpectraArmyData d) {
        JsonObject o = new JsonObject();
        JsonArray soldiers = new JsonArray();
        for (SpectraArmyData.SoldierData s : d.soldiers) {
            JsonObject so = new JsonObject();
            so.addProperty("id", s.id);
            so.addProperty("general", s.general);
            so.addProperty("tier", s.tier);
            so.addProperty("regimentId", s.regimentId);
            so.addProperty("name", s.name == null ? "" : s.name);
            soldiers.add(so);
        }
        o.add("soldiers", soldiers);

        JsonArray regiments = new JsonArray();
        for (SpectraArmyData.RegimentData r : d.regiments) {
            JsonObject ro = new JsonObject();
            ro.addProperty("id", r.id);
            ro.addProperty("name", r.name);
            ro.addProperty("enabled", r.enabled);
            ro.addProperty("locked", r.locked);
            regiments.add(ro);
        }
        o.add("regiments", regiments);

        o.addProperty("nextSoldierId", d.nextSoldierId);
        o.addProperty("nextRegimentId", d.nextRegimentId);
        o.addProperty("legionReadyAt", d.legionReadyAt);
        o.addProperty("totemReadyAt", d.totemReadyAt);
        o.addProperty("generalRespawnAt", d.generalRespawnAt);

        if (d.base != null) {
            JsonObject b = new JsonObject();
            b.addProperty("dimension", d.base.dimension);
            b.addProperty("x", d.base.x);
            b.addProperty("y", d.base.y);
            b.addProperty("z", d.base.z);
            o.add("base", b);
        }
        return o;
    }

    private static SpectraArmyData fromJson(String uuidStr, JsonObject o) {
        try {
            SpectraArmyData d = new SpectraArmyData();
            d.owner = UUID.fromString(uuidStr);

            if (o.has("soldiers")) {
                for (JsonElement el : o.getAsJsonArray("soldiers")) {
                    JsonObject so = el.getAsJsonObject();
                    SpectraArmyData.SoldierData s = new SpectraArmyData.SoldierData();
                    s.id = so.get("id").getAsInt();
                    s.general = so.has("general") && so.get("general").getAsBoolean();
                    s.tier = so.has("tier") ? so.get("tier").getAsInt() : 0;
                    s.regimentId = so.has("regimentId") ? so.get("regimentId").getAsInt() : -1;
                    s.name = so.has("name") ? so.get("name").getAsString() : "";
                    d.soldiers.add(s);
                }
            }
            if (o.has("regiments")) {
                for (JsonElement el : o.getAsJsonArray("regiments")) {
                    JsonObject ro = el.getAsJsonObject();
                    SpectraArmyData.RegimentData r = new SpectraArmyData.RegimentData();
                    r.id = ro.get("id").getAsInt();
                    r.name = ro.has("name") ? ro.get("name").getAsString() : "Полк";
                    r.enabled = !ro.has("enabled") || ro.get("enabled").getAsBoolean();
                    r.locked = ro.has("locked") && ro.get("locked").getAsBoolean();
                    d.regiments.add(r);
                }
            }
            d.nextSoldierId = o.has("nextSoldierId") ? o.get("nextSoldierId").getAsInt() : 1;
            d.nextRegimentId = o.has("nextRegimentId") ? o.get("nextRegimentId").getAsInt() : 1;
            d.legionReadyAt = o.has("legionReadyAt") ? o.get("legionReadyAt").getAsLong() : 0L;
            d.totemReadyAt = o.has("totemReadyAt") ? o.get("totemReadyAt").getAsLong() : 0L;
            d.generalRespawnAt = o.has("generalRespawnAt") ? o.get("generalRespawnAt").getAsLong() : -1L;

            if (o.has("base") && o.get("base").isJsonObject()) {
                JsonObject b = o.getAsJsonObject("base");
                d.base = new SpectraArmyData.BaseData(
                        b.has("dimension") ? b.get("dimension").getAsString() : "minecraft:overworld",
                        b.get("x").getAsDouble(), b.get("y").getAsDouble(), b.get("z").getAsDouble());
            }
            return d;
        } catch (Exception ex) {
            System.err.println("[VoidSpectra] bad record for " + uuidStr + ": " + ex.getMessage());
            return null;
        }
    }
}
