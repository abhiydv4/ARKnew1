package com.abhishekydv.arksurvival.database;

import com.abhishekydv.arksurvival.player.PlayerProfile;
import com.abhishekydv.arksurvival.stats.Stat;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * YAML storage. All file I/O runs in order on one thread, so a load never overtakes a pending save.
 * Replace this class to move to SQLite.
 */
public final class ProfileStore {
    private final Path dir;
    private final Logger log;
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> new Thread(r, "MinecraftARK-io"));

    public ProfileStore(Path dir, Logger log) {
        this.dir = dir;
        this.log = log;
    }

    public Future<PlayerProfile> load(UUID id) {
        return io.submit(() -> {
            Path file = dir.resolve(id + ".yml");
            PlayerProfile p = new PlayerProfile();
            if (!Files.exists(file)) return p;
            YamlConfiguration y = new YamlConfiguration();
            y.loadFromString(Files.readString(file)); // a corrupt file throws and is left untouched
            if (!y.isInt("level")) throw new IOException("invalid player file " + file);
            p.level = Math.max(1, y.getInt("level"));
            p.xp = Math.max(0, y.getLong("xp"));
            p.statPoints = Math.max(0, y.getInt("stat-points"));
            p.engramPoints = Math.max(0, y.getInt("engram-points"));
            p.water = Math.clamp(y.getDouble("water", 100), 0, 100);
            p.stamina = Math.max(0, y.getDouble("stamina", 100));
            p.hud = y.getBoolean("hud", true);
            for (Stat s : Stat.values()) {
                int n = y.getInt("allocated." + s.key());
                if (n > 0) p.allocated.put(s, n);
            }
            p.engrams.addAll(y.getStringList("engrams"));
            return p;
        });
    }

    /** Serialises on the calling thread, writes on the I/O thread. */
    public void save(UUID id, PlayerProfile p) {
        YamlConfiguration y = new YamlConfiguration();
        y.set("level", p.level);
        y.set("xp", p.xp);
        y.set("stat-points", p.statPoints);
        y.set("engram-points", p.engramPoints);
        y.set("water", p.water);
        y.set("stamina", p.stamina);
        y.set("hud", p.hud);
        p.allocated.forEach((s, n) -> y.set("allocated." + s.key(), n));
        y.set("engrams", new ArrayList<>(p.engrams));
        String data = y.saveToString();
        io.execute(() -> {
            try {
                Files.createDirectories(dir);
                Path tmp = dir.resolve(id + ".tmp");
                Files.writeString(tmp, data, StandardCharsets.UTF_8);
                Files.move(tmp, dir.resolve(id + ".yml"),
                        StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                log.log(Level.SEVERE, "Could not save player " + id, e);
            }
        });
    }

    public void close() {
        io.shutdown();
        try {
            if (!io.awaitTermination(15, TimeUnit.SECONDS)) log.severe("Timed out waiting for player saves");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
