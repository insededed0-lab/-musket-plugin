package com.example.musket;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CrossbowMeta;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class MusketPlugin extends JavaPlugin implements Listener {

    private NamespacedKey musketKey;
    private NamespacedKey ak47Key;
    private NamespacedKey powderKey;
    private NamespacedKey bulletKey;
    private NamespacedKey hydraRocketKey;
    
    private final Map<UUID, Long> reloadMap = new HashMap<>();
    private final Map<UUID, Boolean> isShooting = new HashMap<>();
    private final Map<UUID, Long> akReloadMap = new HashMap<>();
    private final Map<UUID, Integer> akAmmo = new HashMap<>();

    private static final long RELOAD_MS = 3000L;
    private static final int AK_MAGAZINE_SIZE = 30;
    private static final long AK_FIRE_RATE = 100L;

    @Override
    public void onEnable() {
        musketKey = new NamespacedKey(this, "is_musket");
        ak47Key = new NamespacedKey(this, "is_ak47");
        powderKey = new NamespacedKey(this, "musket_powder");
        bulletKey = new NamespacedKey(this, "musket_bullet");
        hydraRocketKey = new NamespacedKey(this, "hydra_rocket");

        getServer().getPluginManager().registerEvents(this, this);

        new BukkitRunnable() {
            @Override
            public void run() {
                long now = System.currentTimeMillis();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    UUID uuid = p.getUniqueId();
                    
                    Long end = reloadMap.get(uuid);
                    if (end != null) {
                        long left = end - now;
                        if (left <= 0) {
                            reloadMap.remove(uuid);
                            p.sendActionBar(Component.text("✔ Мушкет готов", NamedTextColor.GREEN));
                        } else {
                            p.sendActionBar(Component.text("⟳ Перезарядка: " + String.format("%.1f", left / 1000.0) + "с", NamedTextColor.YELLOW));
                        }
                    }
                    
                    Long akEnd = akReloadMap.get(uuid);
                    if (akEnd != null) {
                        long left = akEnd - now;
                        if (left <= 0) {
                            akReloadMap.remove(uuid);
                            akAmmo.put(uuid, AK_MAGAZINE_SIZE);
                            p.sendActionBar(Component.text("✔ АК-47 перезаряжен!", NamedTextColor.GREEN));
                        } else {
                            p.sendActionBar(Component.text("⟳ Перезарядка АК: " + String.format("%.1f", left / 1000.0) + "с", NamedTextColor.YELLOW));
                        }
                    } else if (akAmmo.containsKey(uuid)) {
                        p.sendActionBar(Component.text("🔫 Патроны: " + akAmmo.get(uuid) + " / " + AK_MAGAZINE_SIZE, NamedTextColor.GOLD));
                    }
                }
            }
        }.runTaskTimer(this, 0L, 2L);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;

        if (label.equalsIgnoreCase("musket")) {
            if (!player.hasPermission("musket.give")) return true;
            ItemStack musket = new ItemStack(Material.CROSSBOW);
            CrossbowMeta meta = (CrossbowMeta) musket.getItemMeta();
            meta.displayName(Component.text("Кремнёвый мушкет", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
            meta.setItemModel(new NamespacedKey("musket", "flint_musket"));
            meta.getPersistentDataContainer().set(musketKey, PersistentDataType.BYTE, (byte) 1);
            musket.setItemMeta(meta);
            player.getInventory().addItem(musket);
            return true;
        }

        if (label.equalsIgnoreCase("ak47")) {
            if (!player.hasPermission("musket.give")) return true;
            ItemStack ak = new ItemStack(Material.CROSSBOW);
            CrossbowMeta meta = (CrossbowMeta) ak.getItemMeta();
            meta.displayName(Component.text("АК-47", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false));
            meta.setItemModel(new NamespacedKey("musket", "ak47")); 
            meta.getPersistentDataContainer().set(ak47Key, PersistentDataType.BYTE, (byte) 1);
            ak.setItemMeta(meta);
            player.getInventory().addItem(ak);
            return true;
        }

        if (label.equalsIgnoreCase("hydra")) {
            if (!player.hasPermission("musket.hydra")) return true;
            ItemStack rocket = new ItemStack(Material.FIREWORK_ROCKET);
            FireworkMeta meta = (FireworkMeta) rocket.getItemMeta();
            meta.displayName(Component.text("Ракета Hydra 70", NamedTextColor.DARK_RED).decoration(TextDecoration.ITALIC, false));
            meta.setItemModel(new NamespacedKey("musket", "hydra_rocket"));
            FireworkEffect effect = FireworkEffect.builder().withColor(Color.RED).with(FireworkEffect.Type.BALL).build();
            meta.addEffect(effect);
            meta.getPersistentDataContainer().set(hydraRocketKey, PersistentDataType.BYTE, (byte) 1);
            rocket.setItemMeta(meta);
            player.getInventory().addItem(rocket);
            return true;
        }

        return true;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand == null) return;

        if (hand.getType() == Material.CROSSBOW) {
            ItemMeta meta = hand.getItemMeta();
            if (meta == null) return;

            // ================= МУШКЕТ =================
            if (meta.getPersistentDataContainer().has(musketKey, PersistentDataType.BYTE)) {
                ItemStack offHand = player.getInventory().getItemInOffHand();
                byte powderLoaded = meta.getPersistentDataContainer().getOrDefault(powderKey, PersistentDataType.BYTE, (byte) 0);
                byte bulletLoaded = meta.getPersistentDataContainer().getOrDefault(bulletKey, PersistentDataType.BYTE, (byte) 0);

                if (offHand != null && offHand.getType() == Material.GUNPOWDER && powderLoaded == 0) {
                    meta.getPersistentDataContainer().set(powderKey, PersistentDataType.BYTE, (byte) 1);
                    hand.setItemMeta(meta);
                    if (offHand.getAmount() > 1) offHand.setAmount(offHand.getAmount() - 1);
                    else player.getInventory().setItemInOffHand(null);
                    player.sendActionBar(Component.text("✔ Порох заряжен", NamedTextColor.GREEN));
                    event.setCancelled(true);
                    return;
                }
                if (offHand != null && offHand.getType() == Material.IRON_NUGGET && powderLoaded == 1 && bulletLoaded == 0) {
                    meta.getPersistentDataContainer().set(bulletKey, PersistentDataType.BYTE, (byte) 1);
                    hand.setItemMeta(meta);
                    if (offHand.getAmount() > 1) offHand.setAmount(offHand.getAmount() - 1);
                    else player.getInventory().setItemInOffHand(null);
                    player.sendActionBar(Component.text("✔ Пуля заряжена", NamedTextColor.GREEN));
                    event.setCancelled(true);
                    return;
                }
                if (powderLoaded == 0 || bulletLoaded == 0) {
                    player.sendActionBar(Component.text("⚠ Не заряжено", NamedTextColor.YELLOW));
                    event.setCancelled(true);
                    return;
                }

                Long reloadEnd = reloadMap.get(player.getUniqueId());
                if (reloadEnd != null && System.currentTimeMillis() < reloadEnd) {
                    player.sendActionBar(Component.text("⏳ Перезарядка...", NamedTextColor.RED));
                    event.setCancelled(true);
                    return;
                }

                event.setCancelled(true);
                reloadMap.put(player.getUniqueId(), System.currentTimeMillis() + RELOAD_MS);
                meta.getPersistentDataContainer().set(powderKey, PersistentDataType.BYTE, (byte) 0);
                meta.getPersistentDataContainer().set(bulletKey, PersistentDataType.BYTE, (byte) 0);
                hand.setItemMeta(meta);

                Location eye = player.getEyeLocation();
                Vector direction = eye.getDirection().clone();
                Snowball bullet = player.launchProjectile(Snowball.class);
                bullet.setVelocity(direction.multiply(4.0));
                bullet.setGravity(true);
                bullet.getPersistentDataContainer().set(bulletKey, PersistentDataType.BYTE, (byte) 1);

                ArmorStand visualBullet = player.getWorld().spawn(eye.clone().add(direction.clone().multiply(1.5)), ArmorStand.class, stand -> {
                    stand.setInvisible(true); stand.setMarker(true); stand.setGravity(true); stand.setInvulnerable(true);
                    stand.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_NUGGET));
                });
                visualBullet.setVelocity(direction.multiply(4.0));

                Location fx = eye.clone().add(direction.clone().multiply(1.5));
                player.getWorld().spawnParticle(Particle.SMOKE, fx, 5, 0.1, 0.1, 0.1, 0.01);
                player.getWorld().spawnParticle(Particle.FLAME, fx, 3, 0.1, 0.1, 0.1, 0.01);
                player.getWorld().playSound(eye, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 0.9f);

                new BukkitRunnable() {
                    @Override
                    public void run() {
                        if (visualBullet.isValid()) visualBullet.remove();
                    }
                }.runTaskLater(this, 40L);
                return;
            }

            // ================= АК-47 =================
            if (meta.getPersistentDataContainer().has(ak47Key, PersistentDataType.BYTE)) {
                event.setCancelled(true);
                UUID uuid = player.getUniqueId();

                if (akReloadMap.containsKey(uuid)) return;

                int currentAmmo = akAmmo.getOrDefault(uuid, 0);
                if (currentAmmo <= 0) {
                    ItemStack offHand = player.getInventory().getItemInOffHand();
                    if (offHand != null && offHand.getType() == Material.GUNPOWDER && offHand.getAmount() >= 1) {
                        offHand.setAmount(offHand.getAmount() - 1);
                        akReloadMap.put(uuid, System.currentTimeMillis() + 2000L);
                        player.playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_START, 1.0f, 1.0f);
                    } else {
                        player.sendActionBar(Component.text("⚠ Нет патронов (порох)", NamedTextColor.RED));
                    }
                    return;
                }

                if (isShooting.getOrDefault(uuid, false)) return;
                isShooting.put(uuid, true);

                new BukkitRunnable() {
                    @Override
                    public void run() {
                        if (!player.isOnline() || player.getInventory().getItemInMainHand().getType() != Material.CROSSBOW 
                                || !player.getInventory().getItemInMainHand().getItemMeta().getPersistentDataContainer().has(ak47Key, PersistentDataType.BYTE)
                                || !isShooting.getOrDefault(uuid, false)) {
                            isShooting.put(uuid, false);
                            this.cancel();
                            return;
                        }

                        int ammo = akAmmo.getOrDefault(uuid, 0);
                        if (ammo <= 0) {
                            isShooting.put(uuid, false);
                            this.cancel();
                            ItemStack offHand = player.getInventory().getItemInOffHand();
                            if (offHand != null && offHand.getType() == Material.GUNPOWDER && offHand.getAmount() >= 1) {
                                offHand.setAmount(offHand.getAmount() - 1);
                                akReloadMap.put(uuid, System.currentTimeMillis() + 2000L);
                                player.playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_START, 1.0f, 1.0f);
                            }
                            return;
                        }

                        akAmmo.put(uuid, ammo - 1);
                        Location eye = player.getEyeLocation();
                        Vector direction = eye.getDirection().clone();
                        direction.add(new Vector((Math.random() - 0.5) * 0.05, (Math.random() - 0.5) * 0.05, (Math.random() - 0.5) * 0.05));

                        Snowball bullet = player.launchProjectile(Snowball.class);
                        bullet.setVelocity(direction.multiply(5.0));
                        bullet.setGravity(false);
                        bullet.getPersistentDataContainer().set(bulletKey, PersistentDataType.BYTE, (byte) 1);

                        ArmorStand visualBullet = player.getWorld().spawn(eye.clone().add(direction.clone().multiply(1.0)), ArmorStand.class, stand -> {
                            stand.setInvisible(true); stand.setMarker(true); stand.setGravity(false); stand.setInvulnerable(true);
                            stand.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_NUGGET));
                        });
                        visualBullet.setVelocity(direction.multiply(5.0));
                        new BukkitRunnable() { @Override public void run() { if (visualBullet.isValid()) visualBullet.remove(); } }.runTaskLater(MusketPlugin.this, 20L);

                        Location fx = eye.clone().add(direction.clone().multiply(1.5));
                        player.getWorld().spawnParticle(Particle.SMOKE, fx, 2, 0.05, 0.05, 0.05, 0.01);
                        player.getWorld().spawnParticle(Particle.FLAME, fx, 1, 0.05, 0.05, 0.05, 0.01);
                        player.getWorld().playSound(eye, Sound.ENTITY_GENERIC_EXPLODE, 0.5f, 1.5f);
                    }
                }.runTaskTimer(this, 0L, AK_FIRE_RATE);
                return;
            }

            // ================= РАКЕТА HYDRA (ЗАРЯДКА) =================
            ItemStack offHand = player.getInventory().getItemInOffHand();
            if (offHand != null && offHand.getType() == Material.FIREWORK_ROCKET) {
                ItemMeta offMeta = offHand.getItemMeta();
                if (offMeta != null && offMeta.getPersistentDataContainer().has(hydraRocketKey, PersistentDataType.BYTE)) {
                    // Разрешаем игре зарядить ракету в арбалет
                    // Мы не отменяем event, чтобы арбалет зарядился
                    // Но мы должны убедиться, что это наша ракета
                    // А в событии ProjectileLaunchEvent мы её перехватим и сделаем крутой
                }
            }
        }
    }

    // === ПЕРЕХВАТ ЗАПУСКА РАКЕТЫ ===
    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof Firework firework)) return;
        if (!(firework.getShooter() instanceof Player player)) return;

        ItemStack offHand = player.getInventory().getItemInOffHand();
        if (offHand != null && offHand.getType() == Material.FIREWORK_ROCKET) {
            ItemMeta meta = offHand.getItemMeta();
            if (meta != null && meta.getPersistentDataContainer().has(hydraRocketKey, PersistentDataType.BYTE)) {
                // Это наша ракета! Меняем её свойства
                FireworkMeta fwMeta = (FireworkMeta) meta;
                fwMeta.clearEffects(); 
                fwMeta.setPower(1); 
                firework.setFireworkMeta(fwMeta);
                
                firework.getPersistentDataContainer().set(hydraRocketKey, PersistentDataType.BYTE, (byte) 1);

                // Шлейф дыма и огня
                new BukkitRunnable() {
                    @Override
                    public void run() {
                        if (firework.isDead() || !firework.isValid()) {
                            this.cancel();
                            return;
                        }
                        Location loc = firework.getLocation();
                        loc.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, loc, 2, 0.05, 0.05, 0.05, 0.01);
                        loc.getWorld().spawnParticle(Particle.FLAME, loc, 3, 0.05, 0.05, 0.05, 0.02);
                    }
                }.runTaskTimer(this, 0L, 1L);

                // Тратим ракету (игра может сделать это сама, но мы подстрахуемся)
                if (offHand.getAmount() > 1) offHand.setAmount(offHand.getAmount() - 1);
                else player.getInventory().setItemInOffHand(null);
            }
        }
    }

    @EventHandler
    public void onInteractRelease(PlayerInteractEvent event) {
        if (event.getAction() != Action.LEFT_CLICK_AIR && event.getAction() != Action.LEFT_CLICK_BLOCK) return;
        isShooting.put(event.getPlayer().getUniqueId(), false);
    }

    @EventHandler
    public void onItemSwitch(PlayerItemHeldEvent event) {
        isShooting.put(event.getPlayer().getUniqueId(), false);
    }

    // === ВЗРЫВ РАКЕТЫ ===
    @EventHandler
    public void onRocketHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Firework firework)) return;
        if (!firework.getPersistentDataContainer().has(hydraRocketKey, PersistentDataType.BYTE)) return;

        Location loc = firework.getLocation();
        World world = loc.getWorld();
        firework.remove();

        world.createExplosion(loc, 1.0f, false, true);

        int radius = 1;
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    Location blockLoc = loc.clone().add(x, y, z);
                    org.bukkit.block.Block block = blockLoc.getBlock();
                    if (block.getType() == Material.BEDROCK || block.getType() == Material.OBSIDIAN) continue;
                    if (block.getType() == Material.AIR && blockLoc.distance(loc) <= radius) {
                        org.bukkit.block.Block below = block.getLocation().subtract(0, 1, 0).getBlock();
                        if (below.getType().isSolid() && Math.random() < 0.75) block.setType(Material.FIRE);
                    }
                }
            }
        }

        world.spawnParticle(Particle.EXPLOSION, loc, 1, 0, 0, 0, 0);
        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (ticks >= 10) { this.cancel(); return; }
                double height = 0.5 + (ticks * 0.4);
                Location smokeLoc = loc.clone().add(0, height, 0);
                double spread = 1.0 + (ticks * 0.3);
                world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, smokeLoc, 15, spread, 0.2, spread, 0.02);
                world.spawnParticle(Particle.LARGE_SMOKE, smokeLoc, 10, spread, 0.2, spread, 0.05);
                world.spawnParticle(Particle.SMOKE, smokeLoc, 20, spread, 0.2, spread, 0.05);
                if (ticks < 4) world.spawnParticle(Particle.FLAME, loc.clone().add(0, 0.5, 0), 10, 0.5, 0.2, 0.5, 0.05);
                ticks++;
            }
        }.runTaskTimer(this, 0L, 1L);

        world.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 3.0f, 0.8f);
    }

    @EventHandler
    public void onSnowballHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Snowball snowball)) return;
        if (!snowball.getPersistentDataContainer().has(bulletKey, PersistentDataType.BYTE)) return;
        if (event.getEntity() instanceof LivingEntity living) {
            event.setDamage(14.0);
            living.getWorld().playSound(living.getLocation(), Sound.ENTITY_PLAYER_HURT, 1.5f, 0.7f);
            living.getWorld().spawnParticle(Particle.CRIT, living.getLocation().add(0, 1, 0), 10, 0.2, 0.2, 0.2, 0.1);
            snowball.remove();
        }
    }
}
