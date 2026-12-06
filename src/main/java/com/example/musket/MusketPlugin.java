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
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerInteractEvent;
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
    private NamespacedKey powderKey;
    private NamespacedKey bulletKey;
    private NamespacedKey hydraRocketKey;
    private final Map<UUID, Long> reloadMap = new HashMap<>();
    private static final long RELOAD_MS = 3000L;

    @Override
    public void onEnable() {
        musketKey = new NamespacedKey(this, "is_musket");
        powderKey = new NamespacedKey(this, "musket_powder");
        bulletKey = new NamespacedKey(this, "musket_bullet");
        hydraRocketKey = new NamespacedKey(this, "hydra_rocket");

        getServer().getPluginManager().registerEvents(this, this);

        // Таймер перезарядки и ActionBar
        new BukkitRunnable() {
            @Override
            public void run() {
                long now = System.currentTimeMillis();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    Long end = reloadMap.get(p.getUniqueId());
                    if (end != null) {
                        long left = end - now;
                        if (left <= 0) {
                            reloadMap.remove(p.getUniqueId());
                            p.sendActionBar(Component.text("✔ Готов к выстрелу", NamedTextColor.GREEN));
                        } else {
                            p.sendActionBar(Component.text("⟳ Перезарядка: " + String.format("%.1f", left / 1000.0) + "с", NamedTextColor.YELLOW));
                        }
                    }
                }
            }
        }.runTaskTimer(this, 0L, 2L);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;

        // ================= КОМАНДА /MUSKET =================
        if (label.equalsIgnoreCase("musket")) {
            if (!player.hasPermission("musket.give")) return true;
            ItemStack musket = new ItemStack(Material.CROSSBOW);
            CrossbowMeta meta = (CrossbowMeta) musket.getItemMeta();
            meta.displayName(Component.text("Кремнёвый мушкет", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
            meta.setItemModel(new NamespacedKey("musket", "flint_musket"));
            meta.getPersistentDataContainer().set(musketKey, PersistentDataType.BYTE, (byte) 1);
            musket.setItemMeta(meta);
            player.getInventory().addItem(musket);
            player.sendMessage(Component.text("🔫 Ты получил Кремнёвый мушкет!", NamedTextColor.GRAY));
            return true;
        }

        // ================= КОМАНДА /HYDRA =================
        if (label.equalsIgnoreCase("hydra")) {
            if (!player.hasPermission("musket.hydra")) return true;
            
            ItemStack rocket = new ItemStack(Material.FIREWORK_ROCKET);
            FireworkMeta meta = (FireworkMeta) rocket.getItemMeta();
            meta.displayName(Component.text("Ракета Hydra 70", NamedTextColor.DARK_RED).decoration(TextDecoration.ITALIC, false));
            
            FireworkEffect effect = FireworkEffect.builder().withColor(Color.RED).with(FireworkEffect.Type.BALL).build();
            meta.addEffect(effect);
            meta.getPersistentDataContainer().set(hydraRocketKey, PersistentDataType.BYTE, (byte) 1);
            
            rocket.setItemMeta(meta);
            player.getInventory().addItem(rocket);
            player.sendMessage(Component.text("🚀 Ты получил Ракету Hydra 70!", NamedTextColor.DARK_RED));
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

        // === ЛОГИКА МУШКЕТА (оставляем без изменений) ===
        if (hand.getType() == Material.CROSSBOW) {
            ItemMeta meta = hand.getItemMeta();
            if (meta == null) return;

            // Мушкет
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
                new BukkitRunnable() { @Override public void run() { if (visualBullet.isValid()) visualBullet.remove(); } }.runTaskLater(this, 40L);
                return;
            }

            // === ЛОГИКА ОБЫЧНОГО АРБАЛЕТА (РАКЕТА) ===
            ItemStack offHand = player.getInventory().getItemInOffHand();
            if (offHand != null && offHand.getType() == Material.FIREWORK_ROCKET) {
                ItemMeta offMeta = offHand.getItemMeta();
                if (offMeta != null && offMeta.getPersistentDataContainer().has(hydraRocketKey, PersistentDataType.BYTE)) {
                    // Запрещаем игре стрелять обычным салютом
                    event.setCancelled(true);

                    Location eye = player.getEyeLocation();
                    Vector direction = eye.getDirection().clone();

                    // Вручную запускаем нашу ракету
                    Firework firework = player.getWorld().spawn(eye, Firework.class);
                    firework.setVelocity(direction.multiply(3.0));
                    firework.setGravity(false);

                    FireworkMeta fwMeta = (FireworkMeta) offHand.getItemMeta();
                    fwMeta.clearEffects();
                    fwMeta.setPower(1);
                    firework.setFireworkMeta(fwMeta);

                    firework.getPersistentDataContainer().set(hydraRocketKey, PersistentDataType.BYTE, (byte) 1);

                    // Шлейф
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

                    // Тратим ракету
                    if (offHand.getAmount() > 1) offHand.setAmount(offHand.getAmount() - 1);
                    else player.getInventory().setItemInOffHand(null);

                    player.playSound(eye, Sound.ITEM_CROSSBOW_SHOOT, 1.0f, 1.0f);
                }
            }
        }
    }
                    @Override
                    public void run() {
                        if (visualBullet.isValid()) visualBullet.remove();
                    }
                }.runTaskLater(this, 40L);
            }
        }
    }

    // === ЗАПУСК РАКЕТЫ ===
    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof Firework firework)) return;
        if (!(firework.getShooter() instanceof Player player)) return;

        ItemStack offHand = player.getInventory().getItemInOffHand();
        if (offHand != null && offHand.getType() == Material.FIREWORK_ROCKET) {
            ItemMeta meta = offHand.getItemMeta();
            if (meta != null && meta.getPersistentDataContainer().has(hydraRocketKey, PersistentDataType.BYTE)) {
                
                FireworkMeta fwMeta = (FireworkMeta) meta;
                fwMeta.clearEffects(); 
                fwMeta.setPower(1); 
                firework.setFireworkMeta(fwMeta);
                
                firework.getPersistentDataContainer().set(hydraRocketKey, PersistentDataType.BYTE, (byte) 1);

                // Шлейф дыма и огня при полёте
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

                // Тратим ракету
                if (offHand.getAmount() > 1) offHand.setAmount(offHand.getAmount() - 1);
                else player.getInventory().setItemInOffHand(null);
            }
        }
    }

    // === ВЗРЫВ РАКЕТЫ ===
    @EventHandler
    public void onRocketHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Firework firework)) return;
        if (!firework.getPersistentDataContainer().has(hydraRocketKey, PersistentDataType.BYTE)) return;

        Location loc = firework.getLocation();
        World world = loc.getWorld();
        firework.remove();

        // Взрыв (слабый)
        world.createExplosion(loc, 1.0f, false, true);

        // Огонь (75% шанс)
        int radius = 1;
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    Location blockLoc = loc.clone().add(x, y, z);
                    org.bukkit.block.Block block = blockLoc.getBlock();
                    
                    if (block.getType() == Material.BEDROCK || block.getType() == Material.OBSIDIAN) continue;

                    if (block.getType() == Material.AIR && blockLoc.distance(loc) <= radius) {
                        org.bukkit.block.Block below = block.getLocation().subtract(0, 1, 0).getBlock();
                        if (below.getType().isSolid()) {
                            if (Math.random() < 0.75) {
                                block.setType(Material.FIRE);
                            }
                        }
                    }
                }
            }
        }

        // Эффекты взрыва
        world.spawnParticle(Particle.EXPLOSION, loc, 1, 0, 0, 0, 0);

        // Анимация "Гриба" (4 блока вверх)
        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (ticks >= 10) {
                    this.cancel();
                    return;
                }
                double height = 0.5 + (ticks * 0.4);
                Location smokeLoc = loc.clone().add(0, height, 0);
                double spread = 1.0 + (ticks * 0.3);
                
                world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, smokeLoc, 15, spread, 0.2, spread, 0.02);
                world.spawnParticle(Particle.LARGE_SMOKE, smokeLoc, 10, spread, 0.2, spread, 0.05);
                world.spawnParticle(Particle.SMOKE, smokeLoc, 20, spread, 0.2, spread, 0.05);
                
                if (ticks < 4) {
                    world.spawnParticle(Particle.FLAME, loc.clone().add(0, 0.5, 0), 10, 0.5, 0.2, 0.5, 0.05);
                }
                ticks++;
            }
        }.runTaskTimer(this, 0L, 1L);

        world.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 3.0f, 0.8f);
    }
}
