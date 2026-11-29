package com.abhishekydv.arksurvival.creatures;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.LivingEntity;
import org.bukkit.attribute.Attribute;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Breeding prototype: compatible owned creatures create a tagged egg.
 * Eggs incubate while carried by their owner; this is a simple first
 * implementation and does not yet model ARK temperature or incubation structures.
 */
public final class BreedingManager implements Listener {
    private final MinecraftARK plugin;
    private final NamespacedKey cooldownKey;
    private final NamespacedKey eggSpeciesKey;
    private final NamespacedKey eggParentAKey;
    private final NamespacedKey eggParentBKey;
    private final NamespacedKey eggLevelAKey;
    private final NamespacedKey eggLevelBKey;
    private final NamespacedKey eggOwnerKey;
    private final NamespacedKey eggProgressKey;
    private final NamespacedKey offspringBornAtKey;
    private final NamespacedKey imprintProgressKey;
    private final NamespacedKey imprintCooldownKey;
    private final NamespacedKey imprintBonusKey;
    private final NamespacedKey mutationCountKey;
    private final NamespacedKey mutationTraitKey;
    private final NamespacedKey eggMutationTraitKey;
    private final NamespacedKey eggMutationCountKey;
    private final NamespacedKey incubatorKey;
    private final NamespacedKey offspringGrowthProgressKey;
    private final NamespacedKey offspringFoodUntilKey;

    public BreedingManager(MinecraftARK plugin) {
        this.plugin = plugin;
        cooldownKey = new NamespacedKey(plugin, "breeding_cooldown_until");
        eggSpeciesKey = new NamespacedKey(plugin, "fertilized_egg_species");
        eggParentAKey = new NamespacedKey(plugin, "egg_parent_a");
        eggParentBKey = new NamespacedKey(plugin, "egg_parent_b");
        eggLevelAKey = new NamespacedKey(plugin, "egg_parent_level_a");
        eggLevelBKey = new NamespacedKey(plugin, "egg_parent_level_b");
        eggOwnerKey = new NamespacedKey(plugin, "egg_owner");
        eggProgressKey = new NamespacedKey(plugin, "egg_incubation_seconds");
        offspringBornAtKey = new NamespacedKey(plugin, "offspring_born_at");
        imprintProgressKey = new NamespacedKey(plugin, "imprint_progress");
        imprintCooldownKey = new NamespacedKey(plugin, "imprint_cooldown_until");
        imprintBonusKey = new NamespacedKey(plugin, "imprint_bonus_applied");
        mutationCountKey = new NamespacedKey(plugin, "creature_mutation_count");
        mutationTraitKey = new NamespacedKey(plugin, "creature_mutation_trait");
        eggMutationTraitKey = new NamespacedKey(plugin, "egg_mutation_trait");
        eggMutationCountKey = new NamespacedKey(plugin, "egg_mutation_count");
        incubatorKey = new NamespacedKey(plugin, "egg_incubator");
        offspringGrowthProgressKey = new NamespacedKey(plugin, "offspring_growth_progress");
        offspringFoodUntilKey = new NamespacedKey(plugin, "offspring_food_until");
    }

    /** Sneak + right-click one owned creature to pair it with a nearby compatible creature. */
    @EventHandler(ignoreCancelled = true)
    public void tryBreed(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !event.getPlayer().isSneaking()) return;
        Entity first = event.getRightClicked();
        if (!plugin.creatures().isArkCreature(first)) return;

        Player player = event.getPlayer();
        UUID owner = plugin.taming().owner(first);
        if (owner == null || !owner.equals(player.getUniqueId())) return;

        event.setCancelled(true);
        if (!plugin.getConfig().getBoolean("breeding.enabled", true)) {
            player.sendMessage(Component.text("Breeding is currently disabled."));
            return;
        }
        if (!first.isValid() || first.isDead() || first.getPassengers().size() > 0
                || plugin.taming().isKnockedOut(first)) {
            player.sendMessage(Component.text("This creature must be alive, conscious, and not mounted to breed."));
            return;
        }

        long now = System.currentTimeMillis();
        long firstReady = cooldownUntil(first);
        if (firstReady > now) {
            player.sendMessage(Component.text("This creature needs " + formatRemaining(firstReady - now) + " before breeding again."));
            return;
        }

        String species = plugin.creatures().creatureId(first);
        String firstSex = plugin.creatures().sex(first);
        double radius = Math.max(1.0, plugin.getConfig().getDouble("breeding.search-radius", 6.0));
        Entity partner = null;
        for (Entity candidate : first.getNearbyEntities(radius, radius, radius)) {
            if (!plugin.creatures().isArkCreature(candidate) || candidate.getUniqueId().equals(first.getUniqueId())) continue;
            if (!candidate.isValid() || candidate.isDead()
                    || !candidate.getWorld().equals(first.getWorld())
                    || candidate.getLocation().distanceSquared(first.getLocation()) > radius * radius) continue;
            if (!species.equalsIgnoreCase(plugin.creatures().creatureId(candidate))) continue;
            if (!player.getUniqueId().equals(plugin.taming().owner(candidate))) continue;
            if (plugin.taming().isKnockedOut(candidate) || !candidate.getPassengers().isEmpty()) continue;
            if (firstSex.equals(plugin.creatures().sex(candidate))) continue;
            if (cooldownUntil(candidate) > now) continue;
            partner = candidate;
            break;
        }

        if (partner == null) {
            player.sendMessage(Component.text("No compatible nearby partner found. You need an owned, conscious "
                    + (firstSex.equals("Male") ? "Female" : "Male") + " " + species + " within " + radius + " blocks, off cooldown."));
            return;
        }

        ItemStack egg = createEgg(player, first, partner, species);
        if (!player.getInventory().addItem(egg).isEmpty()) {
            player.sendMessage(Component.text("Make one free inventory slot before breeding. No cooldown was applied."));
            return;
        }

        long cooldownMillis = (long) (Math.max(0.0,
                plugin.getConfig().getDouble("breeding.cooldown-hours", 24.0)) * 3_600_000L);
        long readyAt = now + cooldownMillis;
        first.getPersistentDataContainer().set(cooldownKey, PersistentDataType.LONG, readyAt);
        partner.getPersistentDataContainer().set(cooldownKey, PersistentDataType.LONG, readyAt);
        player.sendMessage(Component.text("Breeding successful! A fertilized " + species + " egg was added to your inventory."));
        player.sendMessage(Component.text("Keep the egg in your inventory near a placed Egg Incubator and suitable light/weather conditions. Incubation requires "
                + formatRemaining((long) (incubationSeconds(species) * 1000L)) + " of suitable online time."));
    }

    /** Alpha Wyvern and Nameless kills provide the species-specific juvenile care items. */
    @EventHandler(ignoreCancelled = true)
    public void onCreatureCareDrop(EntityDeathEvent event) {
        if (!plugin.creatures().isArkCreature(event.getEntity())) return;
        String species = plugin.creatures().creatureId(event.getEntity());
        int amount = 0;
        String item = null;
        if (species.equals("alpha_fire_wyvern") || species.equals("alpha_blood_crystal_wyvern")) {
            item = "wyvern_milk";
            amount = 5 + java.util.concurrent.ThreadLocalRandom.current().nextInt(6);
        } else if (species.equals("nameless")) {
            item = "nameless_venom";
            amount = 1 + java.util.concurrent.ThreadLocalRandom.current().nextInt(3);
        }
        if (item != null) event.getDrops().addAll(plugin.items().stacks(item, amount));
    }

    /** Advances carried eggs once per second. Progress is saved in item metadata and pauses offline. */
    public void tickIncubation() {
        if (!plugin.getConfig().getBoolean("breeding.enabled", true)) return;
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            ItemStack[] contents = player.getInventory().getStorageContents();
            // Scan the nearby incubator area once per player, not once per egg.
            boolean nearIncubator = hasNearbyIncubator(player);
            int lightLevel = player.getLocation().getBlock().getLightLevel();
            double environmentTemperature = lightLevel / 15.0;
            if (player.getWorld().hasStorm()) environmentTemperature -= 0.15;
            long worldTime = player.getWorld().getTime();
            if (worldTime >= 12500L && worldTime <= 23500L) environmentTemperature -= 0.10;
            environmentTemperature = Math.max(0.0, Math.min(1.0, environmentTemperature));
            for (int slot = 0; slot < contents.length; slot++) {
                ItemStack stack = contents[slot];
                if (stack == null || stack.getType() != Material.TURTLE_EGG || !stack.hasItemMeta()) continue;
                ItemMeta meta = stack.getItemMeta();
                var data = meta.getPersistentDataContainer();
                String species = data.get(eggSpeciesKey, PersistentDataType.STRING);
                String ownerText = data.get(eggOwnerKey, PersistentDataType.STRING);
                // Species-specific wild Wyvern eggs are claimed by the first player who incubates them.
                if (species == null) {
                    String customItemId = plugin.items().id(stack);
                    if (customItemId != null && customItemId.endsWith("_egg")) {
                        String candidateSpecies = customItemId.substring(0, customItemId.length() - 4);
                        if (plugin.settings().creatures().containsKey(candidateSpecies)) {
                            species = candidateSpecies;
                            ownerText = player.getUniqueId().toString();
                            data.set(eggSpeciesKey, PersistentDataType.STRING, species);
                            data.set(eggOwnerKey, PersistentDataType.STRING, ownerText);
                            data.set(eggProgressKey, PersistentDataType.DOUBLE, 0.0);
                            var eggDefinition = plugin.settings().creatures().get(candidateSpecies);
                            int wildEggLevel = java.util.concurrent.ThreadLocalRandom.current()
                                    .nextInt(1, eggDefinition.maxLevel() + 1);
                            data.set(eggLevelAKey, PersistentDataType.INTEGER, wildEggLevel);
                            data.set(eggLevelBKey, PersistentDataType.INTEGER, wildEggLevel);
                            data.set(eggMutationCountKey, PersistentDataType.INTEGER, 0);
                            data.set(eggMutationTraitKey, PersistentDataType.STRING, "NONE");
                            meta.lore(List.of(Component.text("Species: " + species.replace('_', ' ')),
                                    Component.text("Wild egg claimed by " + player.getName()),
                                    Component.text("Incubation requires a nearby Egg Incubator and suitable light/weather conditions.")));
                            stack.setItemMeta(meta);
                        }
                    }
                }
                if (species == null || ownerText == null) continue;

                UUID eggOwner;
                try { eggOwner = UUID.fromString(ownerText); }
                catch (IllegalArgumentException ignored) { continue; }
                if (!eggOwner.equals(player.getUniqueId())) continue;

                // Thermal conditions are calculated once per player inventory tick.
                String conditionPath = "breeding.species-conditions." + species.toLowerCase(java.util.Locale.ROOT) + ".";
                double minTemperature = plugin.getConfig().getDouble(conditionPath + "temperature-min",
                        plugin.getConfig().getDouble("breeding.temperature-min", 0.25));
                double maxTemperature = plugin.getConfig().getDouble(conditionPath + "temperature-max",
                        plugin.getConfig().getDouble("breeding.temperature-max", 1.0));
                int minLight = plugin.getConfig().getInt(conditionPath + "light-min",
                        plugin.getConfig().getInt("breeding.light-min", 8));
                int maxLight = plugin.getConfig().getInt(conditionPath + "light-max",
                        plugin.getConfig().getInt("breeding.light-max", 15));
                boolean temperatureSuitable = environmentTemperature >= minTemperature && environmentTemperature <= maxTemperature
                        && lightLevel >= minLight && lightLevel <= maxLight;
                double progress = data.getOrDefault(eggProgressKey, PersistentDataType.DOUBLE, 0.0);
                double required = incubationSeconds(species);
                if (!temperatureSuitable || !nearIncubator) {
                    meta.lore(eggThermalLore(meta, environmentTemperature, lightLevel, temperatureSuitable, nearIncubator));
                    stack.setItemMeta(meta);
                    player.getInventory().setItem(slot, stack);
                    continue;
                }
                progress += 1.0;
                if (progress < required) {
                    data.set(eggProgressKey, PersistentDataType.DOUBLE, progress);
                    meta.lore(eggLore(meta, species, progress, required));
                    stack.setItemMeta(meta);
                    player.getInventory().setItem(slot, stack);
                    continue;
                }

                Integer levelA = data.get(eggLevelAKey, PersistentDataType.INTEGER);
                Integer levelB = data.get(eggLevelBKey, PersistentDataType.INTEGER);
                int inheritedLevel = Math.max(1, (int) Math.round(((levelA == null ? 1 : levelA)
                        + (levelB == null ? 1 : levelB)) / 2.0));
                var definition = plugin.settings().creatures().get(species.toLowerCase(java.util.Locale.ROOT));
                if (definition == null) {
                    player.sendMessage(Component.text("This egg refers to an unknown creature species and cannot hatch."));
                    continue;
                }
                inheritedLevel = Math.min(inheritedLevel, definition.maxLevel());
                Entity baby = plugin.creatures().spawnEntity(player, species, inheritedLevel);
                if (baby == null) {
                    player.sendMessage(Component.text("Hatching failed. The egg was kept; try again in a clear location."));
                    continue;
                }
                plugin.taming().setOwner(baby, player.getUniqueId());
                var babyData = baby.getPersistentDataContainer();
                babyData.set(offspringBornAtKey, PersistentDataType.LONG, System.currentTimeMillis());
                babyData.set(offspringGrowthProgressKey, PersistentDataType.DOUBLE, 0.0);
                babyData.set(offspringFoodUntilKey, PersistentDataType.LONG, System.currentTimeMillis()
                        + (long) (Math.max(0.0, plugin.getConfig().getDouble("breeding.juvenile-initial-food-seconds", 300.0)) * 1000.0));
                Integer inheritedMutations = data.get(eggMutationCountKey, PersistentDataType.INTEGER);
                String mutationTrait = data.get(eggMutationTraitKey, PersistentDataType.STRING);
                babyData.set(mutationCountKey, PersistentDataType.INTEGER, inheritedMutations == null ? 0 : inheritedMutations);
                if (mutationTrait != null && !mutationTrait.equals("NONE")) {
                    babyData.set(mutationTraitKey, PersistentDataType.STRING, mutationTrait);
                    if (baby instanceof LivingEntity mutated) {
                        if (mutationTrait.equals("HEALTH")) {
                            var attribute = mutated.getAttribute(Attribute.MAX_HEALTH);
                            if (attribute != null) {
                                attribute.setBaseValue(Math.min(1024.0, attribute.getBaseValue() * 1.10));
                                mutated.setHealth(attribute.getBaseValue());
                            }
                        } else if (mutationTrait.equals("DAMAGE")) {
                            var attribute = mutated.getAttribute(Attribute.ATTACK_DAMAGE);
                            if (attribute != null) attribute.setBaseValue(attribute.getBaseValue() * 1.10);
                        }
                    }
                    player.sendMessage(Component.text("A genetic mutation was inherited: " + mutationTrait.toLowerCase(java.util.Locale.ROOT) + "."));
                }
                if (baby instanceof LivingEntity living) {
                    var scale = living.getAttribute(Attribute.SCALE);
                    if (scale != null) scale.setBaseValue(0.60);
                    living.customName(Component.text("Juvenile " + species + " Lv. " + inheritedLevel));
                    living.setCustomNameVisible(true);
                }
                player.getInventory().setItem(slot, null);
                player.sendMessage(Component.text("Your " + species + " egg hatched! A level " + inheritedLevel
                        + " offspring has joined your tamed creatures."));
            }
        }
    }

    /** Owners feed juveniles with configured food; growth pauses when their food timer expires. */
    @EventHandler(ignoreCancelled = true)
    public void tryFeedJuvenile(PlayerInteractEntityEvent event) {
        if (!plugin.getConfig().getBoolean("breeding.enabled", true)
                || event.getHand() != EquipmentSlot.HAND || event.getPlayer().isSneaking()) return;
        Player player = event.getPlayer();
        Entity entity = event.getRightClicked();
        if (!plugin.creatures().isArkCreature(entity)
                || !player.getUniqueId().equals(plugin.taming().owner(entity))
                || !entity.getPersistentDataContainer().has(offspringBornAtKey, PersistentDataType.LONG)) return;
        String foodId = plugin.items().id(player.getInventory().getItemInMainHand());
        if (foodId == null) return;
        String species = plugin.creatures().creatureId(entity);
        List<String> foods = plugin.getConfig().getStringList("breeding.juvenile-foods." + species);
        if (foods.isEmpty()) foods = plugin.getConfig().getStringList("breeding.juvenile-foods.default");
        if (!foods.contains(foodId)) {
            player.sendMessage(Component.text("This juvenile needs: " + String.join(", ", foods) + "."));
            return;
        }
        event.setCancelled(true);
        if (plugin.items().count(player, foodId) < 1) {
            player.sendMessage(Component.text("You need one " + foodId + "."));
            return;
        }
        plugin.items().take(player, foodId, 1);
        long extension = (long) (Math.max(1.0,
                plugin.getConfig().getDouble("breeding.juvenile-food-seconds-per-feed", 300.0)) * 1000.0);
        long current = entity.getPersistentDataContainer().getOrDefault(
                offspringFoodUntilKey, PersistentDataType.LONG, System.currentTimeMillis());
        long now = System.currentTimeMillis();
        entity.getPersistentDataContainer().set(offspringFoodUntilKey, PersistentDataType.LONG,
                Math.max(now, current) + extension);
        player.sendMessage(Component.text("You fed your " + species + ". Juvenile growth can continue for "
                + Math.round(extension / 1000.0) + " more seconds."));
    }

    /** Owner right-clicks a juvenile with an empty hand to complete one imprint interaction. */
    @EventHandler(ignoreCancelled = true)
    public void tryImprint(PlayerInteractEntityEvent event) {
        if (!plugin.getConfig().getBoolean("breeding.enabled", true)) return;
        if (event.getHand() != EquipmentSlot.HAND || event.getPlayer().isSneaking()) return;
        Player player = event.getPlayer();
        if (!player.getInventory().getItemInMainHand().getType().isAir()) return;
        Entity entity = event.getRightClicked();
        if (!plugin.creatures().isArkCreature(entity) || !player.getUniqueId().equals(plugin.taming().owner(entity))) return;
        if (!entity.getPersistentDataContainer().has(offspringBornAtKey, PersistentDataType.LONG)) return;

        event.setCancelled(true);
        long now = System.currentTimeMillis();
        Long readyAt = entity.getPersistentDataContainer().get(imprintCooldownKey, PersistentDataType.LONG);
        if (readyAt != null && readyAt > now) {
            player.sendMessage(Component.text("Next imprint interaction in " + formatRemaining(readyAt - now) + "."));
            return;
        }

        double increase = Math.max(1.0, Math.min(100.0,
                plugin.getConfig().getDouble("breeding.imprint-increase", 20.0)));
        double progress = Math.min(100.0, entity.getPersistentDataContainer()
                .getOrDefault(imprintProgressKey, PersistentDataType.DOUBLE, 0.0) + increase);
        entity.getPersistentDataContainer().set(imprintProgressKey, PersistentDataType.DOUBLE, progress);
        long cooldown = (long) (Math.max(1.0,
                plugin.getConfig().getDouble("breeding.imprint-cooldown-seconds", 300.0)) * 1000L);
        entity.getPersistentDataContainer().set(imprintCooldownKey, PersistentDataType.LONG, now + cooldown);
        player.sendMessage(Component.text("Imprinting: " + (int) progress + "%"));

        Byte applied = entity.getPersistentDataContainer().get(imprintBonusKey, PersistentDataType.BYTE);
        if (progress >= 100.0 && (applied == null || applied != (byte) 1)) {
            if (entity instanceof LivingEntity living) {
                var health = living.getAttribute(Attribute.MAX_HEALTH);
                if (health != null) {
                    health.setBaseValue(Math.min(1024.0, health.getBaseValue() * 1.10));
                    living.setHealth(health.getBaseValue());
                }
                var damage = living.getAttribute(Attribute.ATTACK_DAMAGE);
                if (damage != null) damage.setBaseValue(damage.getBaseValue() * 1.10);
            }
            entity.getPersistentDataContainer().set(imprintBonusKey, PersistentDataType.BYTE, (byte) 1);
            player.sendMessage(Component.text("Full imprint achieved! This creature received a 10% health and attack bonus where supported."));
        }
    }

    /** Grows juveniles only while their food timer is active; progress persists across restarts. */
    public void tickGrowth() {
        long now = System.currentTimeMillis();
        double durationMillis = Math.max(1.0,
                plugin.getConfig().getDouble("breeding.growth-seconds", 1800.0) * 1000.0);
        for (var world : plugin.getServer().getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (!plugin.creatures().isArkCreature(entity) || !(entity instanceof LivingEntity living)) continue;
                if (!entity.getPersistentDataContainer().has(offspringBornAtKey, PersistentDataType.LONG)) continue;
                double progress = entity.getPersistentDataContainer().getOrDefault(
                        offspringGrowthProgressKey, PersistentDataType.DOUBLE, 0.0);
                long foodUntil = entity.getPersistentDataContainer().getOrDefault(
                        offspringFoodUntilKey, PersistentDataType.LONG, 0L);
                if (foodUntil > now) progress = Math.min(durationMillis, progress + 1000.0);
                entity.getPersistentDataContainer().set(offspringGrowthProgressKey, PersistentDataType.DOUBLE, progress);
                double ratio = Math.max(0.0, Math.min(1.0, progress / durationMillis));
                var scale = living.getAttribute(Attribute.SCALE);
                if (scale != null) scale.setBaseValue(0.60 + 0.40 * ratio);
                String species = plugin.creatures().creatureId(entity);
                int level = plugin.creatures().level(entity);
                var definition = plugin.settings().creatures().get(species.toLowerCase(java.util.Locale.ROOT));
                String displayName = definition == null ? species : definition.name();
                living.customName(Component.text((ratio >= 1.0 ? displayName : "Juvenile " + displayName)
                        + " Lv. " + level + (ratio < 1.0 && foodUntil <= now ? " (needs food)" : "")));
                living.setCustomNameVisible(true);
                if (ratio >= 1.0) {
                    entity.getPersistentDataContainer().remove(offspringBornAtKey);
                    entity.getPersistentDataContainer().remove(offspringGrowthProgressKey);
                    entity.getPersistentDataContainer().remove(offspringFoodUntilKey);
                    if (scale != null) scale.setBaseValue(1.0);
                }
            }
        }
    }

    /** Finds a plugin-tagged barrel incubator near the owner; ordinary barrels do not qualify. */
    private boolean hasNearbyIncubator(Player player) {
        int radius = Math.max(1, plugin.getConfig().getInt("breeding.incubator-radius", 8));
        Block center = player.getLocation().getBlock();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -4; y <= 4; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + z * z > radius * radius) continue;
                    Block block = center.getRelative(x, y, z);
                    if (block.getType() != Material.BARREL) continue;
                    if (!(block.getState() instanceof Barrel barrel)) continue;
                    Byte tagged = barrel.getPersistentDataContainer().get(incubatorKey, PersistentDataType.BYTE);
                    if (tagged != null && tagged == (byte) 1) return true;
                }
            }
        }
        return false;
    }

    private List<Component> eggThermalLore(ItemMeta meta, double temperature, int light, boolean suitable, boolean nearIncubator) {
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.removeIf(line -> {
            String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(line);
            return plain.startsWith("Environment:") || plain.startsWith("Incubator:");
        });
        lore.add(Component.text("Environment: " + (suitable ? "Suitable" : "Unsuitable")
                + " | thermal index " + String.format(java.util.Locale.ROOT, "%.2f", temperature)
                + " | light " + light));
        lore.add(Component.text("Incubator: " + (nearIncubator ? "Nearby" : "Not nearby")));
        return lore;
    }

    private List<Component> eggLore(ItemMeta meta, String species, double progress, double required) {
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.removeIf(line -> {
            String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(line);
            return plain.startsWith("Incubation:");
        });
        lore.add(Component.text("Incubation: " + (int) Math.min(100, progress / required * 100) + "%"));
        return lore;
    }

    private ItemStack createEgg(Player player, Entity a, Entity b, String species) {
        ItemStack egg = new ItemStack(Material.TURTLE_EGG, 1);
        ItemMeta meta = egg.getItemMeta();
        meta.displayName(Component.text("Fertilized " + species + " Egg"));
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("Species: " + species));
        lore.add(Component.text("Parent A: " + plugin.creatures().sex(a) + " Lv. " + plugin.creatures().level(a)));
        lore.add(Component.text("Parent B: " + plugin.creatures().sex(b) + " Lv. " + plugin.creatures().level(b)));
        lore.add(Component.text("Owner: " + player.getName()));
        lore.add(Component.text("Incubation: 0%"));
        lore.add(Component.text("Keep in your inventory while online."));
        lore.add(Component.text("Incubation requires a nearby Egg Incubator and suitable light/weather conditions."));
        meta.lore(lore);
        var data = meta.getPersistentDataContainer();
        data.set(eggSpeciesKey, PersistentDataType.STRING, species);
        data.set(eggParentAKey, PersistentDataType.STRING, a.getUniqueId().toString());
        data.set(eggParentBKey, PersistentDataType.STRING, b.getUniqueId().toString());
        data.set(eggLevelAKey, PersistentDataType.INTEGER, plugin.creatures().level(a));
        data.set(eggLevelBKey, PersistentDataType.INTEGER, plugin.creatures().level(b));
        data.set(eggOwnerKey, PersistentDataType.STRING, player.getUniqueId().toString());
        data.set(eggProgressKey, PersistentDataType.DOUBLE, 0.0);
        int mutationsA = a.getPersistentDataContainer().getOrDefault(mutationCountKey, PersistentDataType.INTEGER, 0);
        int mutationsB = b.getPersistentDataContainer().getOrDefault(mutationCountKey, PersistentDataType.INTEGER, 0);
        int mutationCap = Math.max(0, plugin.getConfig().getInt("breeding.max-lineage-mutations", 20));
        int inheritedMutations = Math.min(mutationCap, Math.max(0, mutationsA) + Math.max(0, mutationsB));
        String traitA = a.getPersistentDataContainer().getOrDefault(mutationTraitKey, PersistentDataType.STRING, "NONE");
        String traitB = b.getPersistentDataContainer().getOrDefault(mutationTraitKey, PersistentDataType.STRING, "NONE");
        List<String> inheritedTraits = new ArrayList<>();
        if (!traitA.equals("NONE")) inheritedTraits.add(traitA);
        if (!traitB.equals("NONE")) inheritedTraits.add(traitB);
        String mutationTrait = inheritedTraits.isEmpty() ? "NONE"
                : inheritedTraits.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(inheritedTraits.size()));
        double mutationChance = Math.max(0.0, Math.min(100.0,
                plugin.getConfig().getDouble("breeding.mutation-chance-percent", 2.5)));
        if (inheritedMutations < mutationCap
                && java.util.concurrent.ThreadLocalRandom.current().nextDouble(100.0) < mutationChance) {
            inheritedMutations++;
            mutationTrait = java.util.concurrent.ThreadLocalRandom.current().nextBoolean() ? "HEALTH" : "DAMAGE";
        }
        data.set(eggMutationCountKey, PersistentDataType.INTEGER, inheritedMutations);
        data.set(eggMutationTraitKey, PersistentDataType.STRING, mutationTrait);
        lore.add(Component.text("Mutation count: " + inheritedMutations + (mutationTrait.equals("NONE") ? "" : " (new " + mutationTrait.toLowerCase(java.util.Locale.ROOT) + " mutation)")));
        meta.lore(lore);
        egg.setItemMeta(meta);
        return egg;
    }

    private double incubationSeconds(String species) {
        double fallback = plugin.getConfig().getDouble("breeding.incubation-seconds", 300.0);
        return Math.max(1.0, plugin.getConfig().getDouble(
                "breeding.species-incubation-seconds." + species.toLowerCase(java.util.Locale.ROOT), fallback));
    }

    private long cooldownUntil(Entity entity) {
        Long value = entity.getPersistentDataContainer().get(cooldownKey, PersistentDataType.LONG);
        return value == null ? 0L : value;
    }

    private String formatRemaining(long millis) {
        long totalMinutes = Math.max(0L, (millis + 59_999L) / 60_000L);
        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;
        return hours + "h " + minutes + "m";
    }
}
