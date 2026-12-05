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

        // Команда выдачи мушкета
        if (command.getName().equalsIgnoreCase("musket")) {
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
            player.sendMessage(Component.text("🔫 Ты получил Кремнёвый мушкет!", NamedTextColor.GRAY));
            return true;
        }

        // Команда выдачи ракеты Hydra 70
        if (command.getName().equalsIgnoreCase("hydra")) {
            if (!player.hasPermission("musket.hydra")) return true;
            
            ItemStack rocket = new ItemStack(Material.FIREWORK_ROCKET);
            FireworkMeta meta = (FireworkMeta) rocket.getItemMeta();
            
            // Делаем её красивой и уникальной
            meta.displayName(Component.text("Ракета Hydra 70", NamedTextColor.DARK_RED).decoration(TextDecoration.ITALIC, false));
            
            // Добавляем стандартный эффект взрыва, чтобы игра не ругалась, но в коде мы его перезапишем
            FireworkEffect effect = FireworkEffect.builder()
                    .withColor(Color.RED)
                    .with(FireworkEffect.Type.BALL)
                    .build();
            meta.addEffect(effect);
            
            // Вешаем нашу метку (PDC)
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

        // === ЛОГИКА ДЛЯ МУШКЕТА ===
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

                // Выстрел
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

    // Перехватываем запуск ракеты из арбалета
    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof Firework firework)) return;
        if (!(firework.getShooter() instanceof Player player)) return;

        // Проверяем, что в левой руке была наша уникальная ракета
        ItemStack offHand = player.getInventory().getItemInOffHand();
        if (offHand != null && offHand.getType() == Material.FIREWORK_ROCKET) {
            ItemMeta meta = offHand.getItemMeta();
            if (meta != null && meta.getPersistentDataContainer().has(hydraRocketKey, PersistentDataType.BYTE)) {
                // Это наша ракета!
                FireworkMeta fwMeta = (FireworkMeta) meta;
                fwMeta.clearEffects(); // Убираем стандартный салют
                fwMeta.setPower(2); // Время полета
                firework.setFireworkMeta(fwMeta);
                
                firework.getPersistentDataContainer().set(hydraRocketKey, PersistentDataType.BYTE, (byte) 1);

                // Шлейф (частицы костра и огня душ)
                new BukkitRunnable() {
                    @Override
                    public void run() {
                        if (firework.isDead() || !firework.isValid()) {
                            this.cancel();
                            return;
                        }
                        Location loc = firework.getLocation();
                        loc.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, loc, 5, 0.2, 0.2, 0.2, 0.01);
                        loc.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, loc, 2, 0.1, 0.1, 0.1, 0.01);
                    }
                }.runTaskTimer(this, 0L, 1L);

                // Тратим ракету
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

        // Ломаем блоки (слабо)
        event.blockList().removeIf(block -> block.getType() == Material.BEDROCK || block.getType() == Material.OBSIDIAN);
        
        // Сам взрыв с огнем (2.0f - сила)
        world.createExplosion(loc, 2.0f, true, true); 

        // Эффекты
        world.spawnParticle(Particle.FIREWORK, loc, 1, 0, 0, 0, 0);
        world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, loc, 50, 1.5, 1.5, 1.5, 0.1);
        world.spawnParticle(Particle.FLAME, loc, 30, 1.0, 1.0, 1.0, 0.1);

        // Звук динамита
        world.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 0.8f);

        firework.remove();
    }
}
