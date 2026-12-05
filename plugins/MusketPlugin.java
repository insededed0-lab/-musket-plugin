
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
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CrossbowMeta;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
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
                            double seconds = left / 1000.0;
                            p.sendActionBar(Component.text(
                                    "⟳ Перезарядка: " + String.format("%.1f", seconds) + "с",
                                    NamedTextColor.YELLOW));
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
            meta.getPersistentDataContainer().set(powderKey, PersistentDataType.BYTE, (byte) 0);
            meta.getPersistentDataContainer().set(bulletKey, PersistentDataType.BYTE, (byte) 0);
            musket.setItemMeta(meta);
            player.getInventory().addItem(musket);
            return true;
        }

        if (label.equalsIgnoreCase("hydra")) {
            if (!player.hasPermission("musket.hydra")) return true;
            
            ItemStack rocket = new ItemStack(Material.FIREWORK_ROCKET);
            FireworkMeta meta = (FireworkMeta) rocket.getItemMeta();
            meta.displayName(Component.text("Ракета Hydra 70", NamedTextColor.DARK_RED).decoration(TextDecoration.ITALIC, false));
            
            // Оставляем эффект, чтобы игра поняла, что это взрывной фейерверк
            FireworkEffect effect = FireworkEffect.builder()
                    .withColor(Color.RED)
                    .with(FireworkEffect.Type.BURST)
                    .build();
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

        // === ЛОГИКА МУШКЕТА ===
        if (hand.getType() == Material.CROSSBOW) {
            ItemMeta meta = hand.getItemMeta();
            if (meta != null && meta.getPersistentDataContainer().has(musketKey, PersistentDataType.BYTE)) {
                ItemStack offHand = player.getInventory().getItemInOffHand();
                byte powderLoaded = meta.getPersistentDataContainer().getOrDefault(powderKey, PersistentDataType.BYTE, (byte) 0);
                byte bulletLoaded = meta.getPersistentDataContainer().getOrDefault(bulletKey, PersistentDataType.BYTE, (byte) 0);

                // Зарядка пороха
                if (offHand != null && offHand.getType() == Material.GUNPOWDER && powderLoaded == 0) {
                    meta.getPersistentDataContainer().set(powderKey, PersistentDataType.BYTE, (byte) 1);
                    hand.setItemMeta(meta);
                    if (offHand.getAmount() > 1) offHand.setAmount(offHand.getAmount() - 1);
                    else player.getInventory().setItemInOffHand(null);
                    player.sendActionBar(Component.text("✔ Порох заряжен", NamedTextColor.GREEN));
                    event.setCancelled(true);
                    return;
                }

                // Зарядка пули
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

                // Выстрел мушкета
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
                return;
            }

            // === ЛОГИКА ОБЫЧНОГО АРБАЛЕТА С РАКЕТОЙ ===
            ItemStack offHand = player.getInventory().getItemInOffHand();
            if (offHand != null && offHand.getType() == Material.FIREWORK_ROCKET) {
                ItemMeta offMeta = offHand.getItemMeta();
                if (offMeta != null && offMeta.getPersistentDataContainer().has(hydraRocketKey, PersistentDataType.BYTE)) {
                    // Отменяем обычный выстрел
                    event.setCancelled(true);

                    // Запускаем ракету вручную
                    Location eye = player.getEyeLocation();
                    Vector direction = eye.getDirection().clone();

                    Firework firework = player.getWorld().spawn(eye, Firework.class);
                    firework.setVelocity(direction.multiply(3.0)); // Скорость полёта ракеты
                    firework.setGravity(false); // Ракета летит прямо (или true для баллистики, но у нас взрыв по хиту)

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

    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof Firework firework)) return;
        if (!(firework.getShooter() instanceof Player player)) return;

        ItemStack offHand = player.getInventory().getItemInOffHand();
        if (offHand != null && offHand.getType() == Material.FIREWORK_ROCKET) {
            ItemMeta meta = offHand.getItemMeta();
            if (meta != null && meta.getPersistentDataContainer().has(hydraRocketKey, PersistentDataType.BYTE)) {
                
                FireworkMeta fwMeta = (FireworkMeta) meta;
                // НЕ очищаем эффекты полностью, чтобы взрыв сработал, но делаем его коротким
                fwMeta.setPower(1);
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
                        // Обычный огонь вместо синего
                        loc.getWorld().spawnParticle(Particle.FLAME, loc, 5, 0.1, 0.1, 0.1, 0.05);
                        loc.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, loc, 2, 0.1, 0.1, 0.1, 0.01);
                    }
                }.runTaskTimer(this, 0L, 1L);

                if (offHand.getAmount() > 1) offHand.setAmount(offHand.getAmount() - 1);
                else player.getInventory().setItemInOffHand(null);
            }
        }
    }

    @EventHandler
    public void onFireworkExplode(EntityExplodeEvent event) {
        if (!(event.getEntity() instanceof Firework firework)) return;
        if (!firework.getPersistentDataContainer().has(hydraRocketKey, PersistentDataType.BYTE)) return;

        Location loc = firework.getLocation();
        World world = loc.getWorld();

        // Разрушение блоков
        event.blockList().removeIf(block -> block.getType() == Material.BEDROCK || block.getType() == Material.OBSIDIAN);
        
        // Взрыв
        world.createExplosion(loc, 2.0f, true, true); 

        // Эффекты взрыва (без белых звезд)
        world.spawnParticle(Particle.EXPLOSION, loc, 1, 0, 0, 0, 0); 
        world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, loc, 50, 1.5, 1.5, 1.5, 0.1);
        world.spawnParticle(Particle.FLAME, loc, 30, 1.0, 1.0, 1.0, 0.1);

        world.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 0.8f);

        firework.remove();
    }
}
