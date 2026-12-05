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
import org.bukkit.event.entity.EntityExplodeEvent;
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

        // === МУШКЕТ ===
        if (hand.getType() == Material.CROSSBOW) {
            ItemMeta meta = hand.getItemMeta();
            if (meta != null && meta.getPersistentDataContainer().has(musketKey, PersistentDataType.BYTE)) {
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
                    stand.setInvisible(true);
                    stand.setMarker(true);
                    stand.setGravity(true);
                    stand.setInvulnerable(true);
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
            }
        }
    }

    // Перехват запуска ракеты
    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof Firework firework)) return;
        if (!(firework.getShooter() instanceof Player player)) return;

        ItemStack offHand = player.getInventory().getItemInOffHand();
        if (offHand != null && offHand.getType() == Material.FIREWORK_ROCKET) {
            ItemMeta meta = offHand.getItemMeta();
            if (meta != null && meta.getPersistentDataContainer().has(hydraRocketKey, PersistentDataType.BYTE)) {
                
                FireworkMeta fwMeta = (FireworkMeta) meta;
                fwMeta.clearEffects(); // Убираем визуальный салют
                fwMeta.setPower(1); // 1 секунда полета
                firework.setFireworkMeta(fwMeta);
                
                firework.getPersistentDataContainer().set(hydraRocketKey, PersistentDataType.BYTE, (byte) 1);

                new BukkitRunnable() {
                    @Override
                    public void run() {
                        if (firework.isDead() || !firework.isValid()) {
                            this.cancel();
                            return;
                        }
                        Location loc = firework.getLocation();
                        loc.getWorld().spawnParticle(Particle.FLAME, loc, 3, 0.1, 0.1, 0.1, 0.05);
                    }
                }.runTaskTimer(this, 0L, 1L);

                if (offHand.getAmount() > 1) offHand.setAmount(offHand.getAmount() - 1);
                else player.getInventory().setItemInOffHand(null);
            }
        }
    }

    // Взрыв ракеты
    @EventHandler
    public void onFireworkExplode(EntityExplodeEvent event) {
        if (!(event.getEntity() instanceof Firework firework)) return;
        if (!firework.getPersistentDataContainer().has(hydraRocketKey, PersistentDataType.BYTE)) return;

        Location loc = firework.getLocation();
        World world = loc.getWorld();

        // Отменяем стандартный взрыв фейерверка
        event.setCancelled(true);
        firework.remove();

        // === 1. РЕАЛЬНЫЙ ВЗРЫВ (ломает блоки) ===
        world.createExplosion(loc, 3.0f, true, true);

        // === 2. ВОРОНКА С ОГНЁМ (75% шанс) ===
        int radius = 3;
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    Location blockLoc = loc.clone().add(x, y, z);
                    org.bukkit.block.Block block = blockLoc.getBlock();
                    
                    if (block.getType() == Material.BEDROCK || block.getType() == Material.OBSIDIAN) continue;

                    if (block.getType() != Material.AIR && blockLoc.distance(loc) <= radius) {
                        // Шанс разрушения блока
                        if (Math.random() < 0.7) {
                            block.breakNaturally();
                            
                            // Шанс появления огня — теперь 75%
                            if (Math.random() < 0.75) {
                                // Проверяем, что блок воздуха и на него можно поставить огонь (есть блок под ним)
                                org.bukkit.block.Block below = block.getLocation().subtract(0, 1, 0).getBlock();
                                if (below.getType().isSolid()) {
                                    block.setType(Material.FIRE);
                                }
                            }
                        }
                    }
                }
            }
        }

        // === 3. ЭФФЕКТЫ (Дым и вспышка) ===
        world.spawnParticle(Particle.EXPLOSION, loc, 1, 0, 0, 0, 0);
        world.spawnParticle(Particle.LARGE_SMOKE, loc, 30, 1.5, 1.0, 1.5, 0.1);
        world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, loc, 20, 1.0, 1.0, 1.0, 0.05);
        world.spawnParticle(Particle.SMOKE, loc, 40, 2.0, 2.0, 2.0, 0.1);
        world.spawnParticle(Particle.FLAME, loc, 20, 1.0, 1.0, 1.0, 0.1);

        world.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 3.0f, 0.8f);
    }
}
