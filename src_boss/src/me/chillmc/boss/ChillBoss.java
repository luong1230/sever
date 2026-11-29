package me.chillmc.boss;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.*;
import org.bukkit.command.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.*;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.*;

public class ChillBoss extends JavaPlugin implements Listener {
    private World bossWorld;
    private Giant bossEntity;
    private BossBar bossBar;
    private Location statueLoc;
    private final double MAX_HP = 5000.0;
    private int nextMilestone = 4000, countdown = -1;
    private boolean isAnimating = false, battleLocked = false;
    private final Set<String> spawnBuilders = new HashSet<>();
    private final Set<UUID> participants = new HashSet<>();
    private final List<ArmorStand> clones = new ArrayList<>();
    private final Map<UUID, Location> animLock = new HashMap<>(), lastLoc = new HashMap<>();
    private final Map<UUID, Double> dmgMap = new HashMap<>();
    private final Map<UUID, Long> skillCd = new HashMap<>();
    private final Map<UUID, Integer> backUse = new HashMap<>();
    private final Map<UUID, LocalDate> backDay = new HashMap<>();

    @Override
    public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, this);
        spawnBuilders.addAll(getConfig().getStringList("builders"));
        if (getConfig().contains("statue.world")) {
            World w = Bukkit.getWorld(getConfig().getString("statue.world"));
            if (w != null) statueLoc = new Location(w, getConfig().getInt("statue.x"), getConfig().getInt("statue.y"), getConfig().getInt("statue.z"));
        }
        Bukkit.getScheduler().runTaskLater(this, () -> {
            Plugin core = Bukkit.getPluginManager().getPlugin("ChillCore");
            if (core != null) { BlockPlaceEvent.getHandlerList().unregister(core); BlockBreakEvent.getHandlerList().unregister(core); }
            setupArena();
        }, 40L);
        bossBar = Bukkit.createBossBar("§6§lBOSS BÍ NGÔ §c(5000/5000 ❤)", BarColor.YELLOW, BarStyle.SEGMENTED_10);
        startLoop();
    }
    private void startLoop() {
        new BukkitRunnable() {
            int t = 0;
            public void run() {
                if (bossWorld == null) return;
                bossBar.removeAll();
                Location center = new Location(bossWorld, 5000.5, 220.0, 5000.5);
                List<Player> inArena = new ArrayList<>();
                for (Player p : bossWorld.getPlayers()) if (p.getLocation().distanceSquared(center) <= 1225) { bossBar.addPlayer(p); inArena.add(p); }
                if (isAnimating) { bossBar.setTitle("§6§l⚡ BOSS BÍ NGÔ ĐANG GIÁNG TRẦN... ⚡"); return; }
                if (bossEntity == null || bossEntity.isDead()) {
                    battleLocked = false; participants.clear();
                    if (inArena.isEmpty()) { countdown = -1; return; }
                    if (countdown < 0) countdown = 30;
                    int sec = (countdown + 1) / 2;
                    bossBar.setTitle("§eBoss Bí Ngô sắp xuất hiện sau §c" + sec + "s"); bossBar.setProgress(Math.max(0.0, Math.min(1.0, countdown / 30.0)));
                    if (countdown == 30 || countdown == 20 || countdown == 10 || countdown == 6 || countdown == 4 || countdown == 2) {
                        Bukkit.broadcastMessage("§6§l[BOSS BÍ NGÔ] §eBoss sắp xuất hiện sau §c" + sec + " giây§e! Gõ §a/quaivat bingo §f(hoặc §a/boss pumpkin§f) để tham gia!");
                        for (Player pl : Bukkit.getOnlinePlayers()) pl.playSound(pl.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1.0f, 1.2f);
                    }
                    if (countdown-- == 0) { countdown = -1; startCutscene(inArena); }
                    return;
                }
                double hp = Math.max(0, bossEntity.getHealth());
                bossBar.setProgress(Math.min(1.0, hp / MAX_HP)); bossBar.setTitle("§6§lBOSS BÍ NGÔ §c(" + (int)hp + "/5000 ❤)");
                bossWorld.spawnParticle(Particle.FLAME, bossEntity.getLocation().add(0, 3.5, 0), 30, 1.5, 2.5, 1.5, 0.04);
                bossWorld.spawnParticle(Particle.LAVA, bossEntity.getLocation().add(0, 2.5, 0), 8, 1.2, 2.0, 1.2, 0.05);
                Player target = null; double minDist = 1225.0;
                for (Player p : inArena) if (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE) {
                    double d = p.getLocation().distanceSquared(bossEntity.getLocation()); if (d < minDist) { minDist = d; target = p; }
                }
                if (target != null) {
                    Vector dir = target.getLocation().toVector().subtract(bossEntity.getLocation().toVector()).setY(0).normalize();
                    double yVel = bossEntity.getVelocity().getY();
                    if (bossEntity.isOnGround() && (bossEntity.getLocation().add(dir.clone().multiply(1.5)).getBlock().getType().isSolid() || target.getLocation().getY() > bossEntity.getLocation().getY() + 1.0)) yVel = 0.52;
                    bossEntity.setVelocity(minDist > 12.0 ? dir.multiply(0.32).setY(yVel) : new Vector(0, yVel, 0));
                    Location look = bossEntity.getLocation(); look.setDirection(target.getLocation().toVector().subtract(bossEntity.getLocation().toVector())); bossEntity.setRotation(look.getYaw(), look.getPitch());
                    if (minDist <= 20.0 && t % 2 == 0) { bossEntity.swingMainHand(); target.damage(1.0, bossEntity); target.setFireTicks(40); bossWorld.playSound(bossEntity.getLocation(), Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 1.0f, 0.5f); }
                }
                if (t % 16 == 0) {
                    bossWorld.spawnParticle(Particle.EXPLOSION_LARGE, bossEntity.getLocation().add(0, 1, 0), 5);
                    bossWorld.spawnParticle(Particle.FLAME, bossEntity.getLocation().add(0, 0.5, 0), 50, 4.0, 0.5, 4.0, 0.1);
                    bossWorld.playSound(bossEntity.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 0.7f);
                    for (Player p : inArena) if (p.getLocation().distanceSquared(bossEntity.getLocation()) <= 49.0) {
                        p.setVelocity(p.getLocation().toVector().subtract(bossEntity.getLocation().toVector()).normalize().multiply(0.9).setY(0.45)); p.setFireTicks(60);
                    }
                }
                if (hp <= nextMilestone && nextMilestone >= 1000) {
                    nextMilestone -= 1000;
                    for (Player p : inArena) p.sendMessage("§6§l[BOSS BÍ NGÔ] §cTriệu hồi §e5 Đàn Em Bí Ngô§c!");
                    for (int i = 0; i < 5; i++) {
                        double ang = (2 * Math.PI * i) / 5;
                        Zombie m = (Zombie) bossWorld.spawnEntity(bossEntity.getLocation().add(Math.cos(ang)*3, 0, Math.sin(ang)*3), EntityType.ZOMBIE);
                        m.setAdult(); m.setCustomName("§eĐàn Em Bí Ngô"); m.setCustomNameVisible(true);
                        m.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(40.0); m.setHealth(40.0);
                        m.getEquipment().setHelmet(new ItemStack(Material.CARVED_PUMPKIN)); m.getEquipment().setChestplate(new ItemStack(Material.IRON_CHESTPLATE)); m.getEquipment().setItemInMainHand(new ItemStack(Material.STONE_SWORD));
                    }
                }
                t++;
            }
        }.runTaskTimer(this, 10L, 10L);
    }
    private void startCutscene(List<Player> viewers) {
        battleLocked = true; participants.clear(); animLock.clear();
        for (Player v : viewers) { participants.add(v.getUniqueId()); animLock.put(v.getUniqueId(), v.getLocation().clone()); v.sendTitle("§c§l⚠ CẢNH BÁO ⚠", "§6Đàn quạ địa ngục đang triệu hồi Boss!", 5, 40, 10); }
        Bukkit.broadcastMessage("§6§l[BOSS BÍ NGÔ] §cTrận chiến BẮT ĐẦU! Tổng số người tham gia: §e" + participants.size() + " người§c. Đã khóa cửa đấu trường!");
        isAnimating = true; Location spot = new Location(bossWorld, 5000.5, 221.0, 5008.5); List<Bat> crows = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            double ang = (2 * Math.PI * i) / 6; Bat b = (Bat) bossWorld.spawnEntity(spot.clone().add(Math.cos(ang)*10, 10, Math.sin(ang)*10), EntityType.BAT);
            b.setAwake(true); b.setSilent(true); b.setInvulnerable(true); b.setCustomName("§8§lQuạ Địa Ngục"); b.setCustomNameVisible(true); crows.add(b);
        }
        new BukkitRunnable() {
            int step = 0;
            public void run() {
                Location focus = spot.clone().add(0, 2.0, 0);
                if (step <= 35) {
                    double pr = step / 35.0, rad = 10.0 * (1.0 - pr), h = 10.0 * (1.0 - pr); focus = spot.clone().add(0, h + 1.0, 0);
                    for (int i = 0; i < crows.size(); i++) {
                        Bat b = crows.get(i); if (b == null || b.isDead()) continue;
                        double ang = (2 * Math.PI * i) / 6 + (step * 0.25); Location cl = spot.clone().add(Math.cos(ang)*rad, h, Math.sin(ang)*rad); b.teleport(cl);
                        bossWorld.spawnParticle(Particle.SQUID_INK, cl, 6, 0.2, 0.2, 0.2, 0.01); bossWorld.spawnParticle(Particle.FLAME, cl, 8, 0.25, 0.25, 0.25, 0.02);
                    }
                    if (step % 6 == 0) bossWorld.playSound(focus, Sound.ENTITY_ENDER_DRAGON_FLAP, 1.0f, 0.7f);
                } else if (step == 36) {
                    bossWorld.spawnParticle(Particle.EXPLOSION_HUGE, spot.clone().add(0, 1.5, 0), 2); bossWorld.spawnParticle(Particle.FLAME, spot.clone().add(0, 1.5, 0), 80, 2.5, 3.0, 2.5, 0.12);
                    bossWorld.playSound(spot, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.6f); bossWorld.playSound(spot, Sound.ENTITY_WITHER_SPAWN, 1.2f, 0.8f); spawnBossEntity();
                } else if (step <= 55) {
                    double out = (step - 36) / 19.0;
                    for (int i = 0; i < crows.size(); i++) {
                        Bat b = crows.get(i); if (b == null || b.isDead()) continue;
                        double ang = (2 * Math.PI * i) / 6 + (step * 0.15); Location cl = spot.clone().add(Math.cos(ang)*out*16, out*12, Math.sin(ang)*out*16); b.teleport(cl);
                        bossWorld.spawnParticle(Particle.FLAME, cl, 6, 0.2, 0.2, 0.2, 0.02);
                    }
                } else {
                    for (Bat b : crows) if (b != null && !b.isDead()) b.remove();
                    isAnimating = false; for (UUID id : animLock.keySet()) { Player p = Bukkit.getPlayer(id); if (p != null) p.sendTitle("§6§lBOSS BÍ NGÔ", "§eĐã xuất hiện! Chiến đấu ngay!", 5, 30, 10); }
                    animLock.clear(); cancel(); return;
                }
                for (Map.Entry<UUID, Location> en : animLock.entrySet()) {
                    Player p = Bukkit.getPlayer(en.getKey()); if (p != null && p.isOnline() && p.getWorld().equals(bossWorld)) {
                        Location lk = en.getValue().clone(); lk.setDirection(focus.toVector().subtract(lk.clone().add(0, 1.6, 0).toVector())); p.teleport(lk);
                    }
                }
                step++;
            }
        }.runTaskTimer(this, 0L, 2L);
    }

    private void setupArena() {
        bossWorld = Bukkit.getWorlds().get(0); if (bossWorld == null) return;
        int y = 220;
        for (int dx = -22; dx <= 22; dx++) for (int dz = -22; dz <= 22; dz++) {
            int x = 5000 + dx, z = 5000 + dz; double d = Math.sqrt(dx*dx + dz*dz);
            if (d <= 20) { bossWorld.getBlockAt(x, y, z).setType((dx+dz)%2==0 ? Material.SMOOTH_STONE : Material.COBBLESTONE); for (int h = 1; h <= 6; h++) bossWorld.getBlockAt(x, y+h, z).setType(Material.AIR); }
            else if (d <= 21.5) { bossWorld.getBlockAt(x, y+1, z).setType(Material.NETHER_BRICK_FENCE); bossWorld.getBlockAt(x, y+2, z).setType(Math.abs(dx)%4==0 ? Material.JACK_O_LANTERN : Material.AIR); }
        }
    }

    private void spawnBossEntity() {
        if (bossWorld == null) return; if (bossEntity != null && !bossEntity.isDead()) bossEntity.remove();
        Location center = new Location(bossWorld, 5000.5, 220.0, 5000.5);
        for (Zombie z : bossWorld.getEntitiesByClass(Zombie.class)) if (z.getLocation().distanceSquared(center) <= 1600) z.remove();
        dmgMap.clear(); nextMilestone = 4000;
        bossEntity = (Giant) bossWorld.spawnEntity(new Location(bossWorld, 5000.5, 221.0, 5008.5), EntityType.GIANT);
        bossEntity.setCustomName("§6§lBOSS BÍ NGÔ"); bossEntity.setCustomNameVisible(true); bossEntity.setRemoveWhenFarAway(false);
        bossEntity.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(MAX_HP); bossEntity.getAttribute(Attribute.GENERIC_ARMOR).setBaseValue(0.0); bossEntity.setHealth(MAX_HP);
        bossEntity.getEquipment().setHelmet(new ItemStack(Material.JACK_O_LANTERN)); bossEntity.getEquipment().setChestplate(new ItemStack(Material.LEATHER_CHESTPLATE));
        bossEntity.getEquipment().setLeggings(new ItemStack(Material.GOLDEN_LEGGINGS)); bossEntity.getEquipment().setBoots(new ItemStack(Material.LEATHER_BOOTS));
        bossEntity.getEquipment().setItemInMainHand(new ItemStack(Material.GOLDEN_AXE));
    }
    private boolean isVi(Player p) {
        try {
            Plugin c = Bukkit.getPluginManager().getPlugin("ChillCore");
            if (c != null) for (Field f : c.getClass().getDeclaredFields()) {
                f.setAccessible(true); Object v = f.get(c); if (v instanceof Map) { Object l = ((Map<?,?>)v).get(p.getUniqueId()); if (l != null) return !l.toString().toLowerCase().contains("en"); }
            }
        } catch (Exception ignored) {}
        return !p.getLocale().toLowerCase().startsWith("en");
    }

    private ItemStack makeItem(Material mat, String name, List<String> lore, boolean glow) {
        ItemStack it = new ItemStack(mat); ItemMeta m = it.getItemMeta(); m.setDisplayName(name); m.setLore(lore);
        if (glow) m.addEnchant(Enchantment.MENDING, 1, true);
        it.setItemMeta(m); return it;
    }

    private ItemStack getKeyItem(boolean vi) {
        return makeItem(Material.JACK_O_LANTERN, vi ? "§6§lĐầu Bí Ngô Quay Thưởng" : "§6§lLucky Pumpkin Head",
            Arrays.asList(vi ? "§7Chuột phải vào tượng Bí Ngô để quay thưởng" : "§7Right-click Pumpkin Statue to spin", vi ? "§cKhông thể đặt xuống đất" : "§cCannot be placed"), true);
    }

    private void spinCrate(Player p) {
        boolean vi = isVi(p); int r = new Random().nextInt(100);
        if (r < 1) {
            p.getInventory().addItem(makeItem(Material.CARVED_PUMPKIN, vi ? "§d§lĐầu Bí Ngô Kĩ Năng §7[1%]" : "§d§lSkill Pumpkin Head §7[1%]",
                Arrays.asList(vi ? "§aChuột phải: Nhảy 3 block + Chạy nhanh II + 5 Tim (20s)" : "§aRight-click: Jump 3 blocks + Speed II + 5 Hearts (20s)",
                              vi ? "§eHồi chiêu: 30s | Dùng vô hạn" : "§eCooldown: 30s | Unlimited uses", vi ? "§cKhông thể đặt xuống đất" : "§cCannot be placed"), true));
            p.sendMessage(vi ? "§6§l[QUAY THƯỞNG - 1%] §dNỔ HŨ! Trúng §dĐầu Bí Ngô Kĩ Năng§d!" : "§6§l[SPIN - 1%] §dJACKPOT! Won §dSkill Pumpkin Head§d!");
        } else if (r < 3) {
            ItemStack sw = makeItem(Material.IRON_SWORD, vi ? "§b§lKiếm Săn Bí Ngô §7[2%]" : "§b§lPumpkin Hunter Sword §7[2%]", Collections.singletonList(vi ? "§eThần kiếm săn Boss Bí Ngô" : "§ePumpkin Hunter Sword"), true);
            sw.addUnsafeEnchantment(Enchantment.DAMAGE_ALL, 5); sw.addUnsafeEnchantment(Enchantment.DURABILITY, 3);
            sw.addUnsafeEnchantment(Enchantment.FIRE_ASPECT, 2); sw.addUnsafeEnchantment(Enchantment.KNOCKBACK, 2); sw.addUnsafeEnchantment(Enchantment.LOOT_BONUS_MOBS, 3);
            p.getInventory().addItem(sw);
            p.sendMessage(vi ? "§6§l[QUAY THƯỞNG - 2%] §bCỰC HIẾM! Trúng §bKiếm Săn Bí Ngô§b!" : "§6§l[SPIN - 2%] §bRARE! Won §bPumpkin Hunter Sword§b!");
        } else if (r < 15) {
            p.getInventory().addItem(makeItem(Material.PAPER, vi ? "§a§lGiấy Tiền 1000$ §7[12%]" : "§a§l1000$ Banknote §7[12%]", Collections.singletonList(vi ? "§7Chuột phải nhận 1000$" : "§7Right-click for 1000$"), true));
            p.sendMessage(vi ? "§6§l[QUAY THƯỞNG - 12%] §aTrúng §aGiấy Tiền 1000$§a!" : "§6§l[SPIN - 12%] §aWon §a1000$ Banknote§a!");
        } else if (r < 30) {
            p.getInventory().addItem(makeItem(Material.PAPER, vi ? "§e§lGiấy Tiền 600$ §7[15%]" : "§e§l600$ Banknote §7[15%]", Collections.singletonList(vi ? "§7Chuột phải nhận 600$" : "§7Right-click for 600$"), true));
            p.sendMessage(vi ? "§6§l[QUAY THƯỞNG - 15%] §eTrúng §eGiấy Tiền 600$§e!" : "§6§l[SPIN - 15%] §eWon §e600$ Banknote§e!");
        } else if (r < 50) {
            if (new Random().nextBoolean()) { p.getInventory().addItem(makeItem(Material.WOODEN_SHOVEL, vi ? "§6§lXẻng Đào Mộ §7[20%]" : "§6§lGrave Digger Shovel §7[20%]", Collections.singletonList(vi ? "§7Xẻng gỗ cổ xưa" : "§7Ancient shovel"), true)); p.sendMessage(vi ? "§6§l[QUAY THƯỞNG - 20%] §6Trúng §6Xẻng Đào Mộ§6!" : "§6§l[SPIN - 20%] §6Won §6Grave Digger Shovel§6!"); }
            else { p.getInventory().addItem(new ItemStack(Material.GOLDEN_APPLE, 4)); p.sendMessage(vi ? "§6§l[QUAY THƯỞNG - 20%] §6Trúng §e4 Táo Vàng§6!" : "§6§l[SPIN - 20%] §6Won §e4 Golden Apples§6!"); }
        } else if (r < 75) {
            if (new Random().nextBoolean()) { p.getInventory().addItem(makeItem(Material.ROTTEN_FLESH, vi ? "§4Thịt Thối Độc Hại §7[25%]" : "§4Cursed Rotten Flesh §7[25%]", Collections.singletonList(vi ? "§7Đồ hơi xui" : "§7Unlucky item"), false)); p.sendMessage(vi ? "§6§l[QUAY THƯỞNG - 25%] §cHơi xui! Trúng §4Thịt Thối§c!" : "§6§l[SPIN - 25%] §cUnlucky! Got §4Rotten Flesh§c!"); }
            else { p.getInventory().addItem(new ItemStack(Material.DIRT, 1)); p.sendMessage(vi ? "§6§l[QUAY THƯỞNG - 25%] §cHơi xui! Trúng §71 Cục Đất§c!" : "§6§l[SPIN - 25%] §cUnlucky! Got §71 Dirt Block§c!"); }
        } else p.sendMessage(vi ? "§6§l[QUAY THƯỞNG - 25%] §7Xui nhất rồi! §cChúc may mắn lần sau!" : "§6§l[SPIN - 25%] §7Worst luck! §cBetter luck next time!");
    }

    @EventHandler
    public void onClickClone(PlayerInteractAtEntityEvent e) {
        if (e.getRightClicked() instanceof ArmorStand && (clones.contains((ArmorStand) e.getRightClicked()) || (e.getRightClicked().getCustomName() != null && e.getRightClicked().getCustomName().contains("luong")))) {
            e.setCancelled(true); Player p = e.getPlayer();
            p.sendMessage("§6§l========================================");
            p.sendMessage("§e§l[ADMIN CHILL MC] §fXin chào §a" + p.getName() + "§f!");
            p.sendMessage("§fTôi là §6§lluong §f- Admin của server §b§lCHILL MC§f!");
            p.sendMessage("§7Cần hỗ trợ hoặc xem lệnh, hãy gõ §e/helpchillmc§7!");
            p.sendMessage("§6§l========================================");
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_YES, 1.0f, 1.1f);
        }
    }

    @EventHandler
    public void onBossHit(EntityDamageByEntityEvent e) {
        if (isAnimating && (animLock.containsKey(e.getDamager().getUniqueId()) || animLock.containsKey(e.getEntity().getUniqueId()))) { e.setCancelled(true); return; }
        if (bossEntity != null && e.getEntity().equals(bossEntity) && e.getDamager() instanceof Player) {
            Player p = (Player) e.getDamager(); dmgMap.put(p.getUniqueId(), dmgMap.getOrDefault(p.getUniqueId(), 0.0) + e.getFinalDamage());
        }
        if ((e.getDamager() instanceof Zombie || e.getDamager() instanceof Giant) && e.getEntity() instanceof Player && e.getDamager().getLocation().distanceSquared(new Location(bossWorld, 5000.5, 220.0, 5000.5)) <= 1600) e.setDamage(1.0);
    }

    @EventHandler
    public void onBossKill(EntityDeathEvent e) {
        if (bossEntity != null && e.getEntity().equals(bossEntity)) {
            battleLocked = false; participants.clear();
            List<Map.Entry<UUID, Double>> top = new ArrayList<>(dmgMap.entrySet()); top.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
            String[] slot = new String[]{"---", "---", "---", "---", "---"}; int[] order = new int[]{2, 1, 3, 4, 0};
            for (int i = 0; i < Math.min(5, top.size()); i++) {
                Player p = Bukkit.getPlayer(top.get(i).getKey()); String name = p != null ? p.getName() : "Unknown";
                slot[order[i]] = "§e#" + (i+1) + " §f" + name + " : §c" + top.get(i).getValue().intValue();
                if (i < 3 && p != null) spinCrate(p);
            }
            Bukkit.broadcastMessage("§6§l================ [ BẢNG XẾP HẠNG BOSS BÍ NGÔ ] ================");
            Bukkit.broadcastMessage(slot[0] + "  |  " + slot[1] + "  |  " + slot[2] + "  |  " + slot[3] + "  |  " + slot[4]);
            Bukkit.broadcastMessage("§6§l===============================================================");
        }
    }
    private boolean isLobby(Location l) { return l != null && l.getWorld() != null && l.getWorld().getName().toLowerCase().contains("lobby"); }
    private boolean isSpawn(Location l) { return l != null && l.getWorld() != null && !isLobby(l) && l.distanceSquared(l.getWorld().getSpawnLocation()) <= 2500; }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onPlace(BlockPlaceEvent e) {
        ItemMeta m = e.getItemInHand().getItemMeta();
        if (m != null && m.hasDisplayName() && (m.getDisplayName().contains("Bí Ngô") || m.getDisplayName().contains("Pumpkin Head"))) { e.setCancelled(true); return; }
        Location l = e.getBlock().getLocation(); String pn = e.getPlayer().getName().toLowerCase();
        if (isLobby(l) || isSpawn(l)) { if (spawnBuilders.contains(pn)) e.setCancelled(false); else { e.setCancelled(true); e.getPlayer().sendMessage("§cBạn chưa được cấp quyền sửa khu vực Spawn!"); } }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onBreak(BlockBreakEvent e) {
        Location l = e.getBlock().getLocation(); String pn = e.getPlayer().getName().toLowerCase();
        if (isLobby(l) || isSpawn(l)) { if (spawnBuilders.contains(pn)) e.setCancelled(false); else { e.setCancelled(true); e.getPlayer().sendMessage("§cBạn chưa được cấp quyền sửa khu vực Spawn!"); } }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer(); if (isAnimating && animLock.containsKey(p.getUniqueId())) { e.setCancelled(true); return; }
        if (e.getClickedBlock() != null && statueLoc != null && e.getClickedBlock().getLocation().equals(statueLoc)) {
            e.setCancelled(true); boolean vi = isVi(p);
            if (e.getAction() == Action.LEFT_CLICK_BLOCK) {
                p.sendMessage("§6§l=== TỈ LỆ QUAY THƯỞNG BÍ NGÔ ===");
                p.sendMessage("§d• 1% §f- Đầu Bí Ngô Kĩ Năng | §b2% §f- Kiếm Săn Bí Ngô (Sắc 5, Lửa 2, Nhặt 3, Bật lùi 2, Mending)");
                p.sendMessage("§a• 12% §f- Giấy 1000$ | §e15% §f- Giấy 600$ | §620% §f- Xẻng / 4 Táo Vàng");
                p.sendMessage("§c• 25% §f- Thịt Thối / Đất | §725% §f- Chúc may mắn lần sau"); return;
            }
            ItemStack hand = p.getInventory().getItemInMainHand();
            if (hand.hasItemMeta() && (hand.getItemMeta().getDisplayName().contains("Quay Thưởng") || hand.getItemMeta().getDisplayName().contains("Lucky Pumpkin"))) {
                hand.setAmount(hand.getAmount() - 1); spinCrate(p);
            } else p.sendMessage(vi ? "§e[TƯỢNG BÍ NGÔ] §fChuột phải cầm §6Đầu Bí Ngô Quay Thưởng §fđể quay | Chuột trái xem %" : "§e[STATUE] §fRight-click with §6Lucky Pumpkin Head §fto spin | Left-click for %");
            return;
        }
        if (e.getItem() == null || !e.getItem().hasItemMeta()) return;
        String dn = e.getItem().getItemMeta().getDisplayName();
        if (dn.contains("Kĩ Năng") || dn.contains("Skill Pumpkin")) {
            e.setCancelled(true); long now = System.currentTimeMillis(), left = (skillCd.getOrDefault(p.getUniqueId(), 0L) - now) / 1000;
            if (left > 0) { p.sendMessage("§cHồi chiêu: §e" + left + "s"); return; }
            skillCd.put(p.getUniqueId(), now + 30000L);
            p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP, 400, 2)); p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 400, 1)); p.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 400, 2));
            p.setHealth(Math.min(p.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue(), p.getHealth() + 10.0)); p.sendMessage("§d§l[KĨ NĂNG BÍ NGÔ] §aĐã kích hoạt trong 20 giây!");
        } else if (dn.contains("1000$") || dn.contains("600$") || dn.contains("500$")) {
            e.setCancelled(true); String amt = dn.contains("1000$") ? "1000" : dn.contains("600$") ? "600" : "500";
            e.getItem().setAmount(e.getItem().getAmount() - 1); Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "eco give " + p.getName() + " " + amt);
            p.sendMessage("§a§l[CHILL MC] §fBạn đã đổi thành công §e" + amt + "$§f!");
        }
    }

    @EventHandler public void onJoin(PlayerJoinEvent e) { Location l = e.getPlayer().getLocation(); if (isLobby(l)) e.getPlayer().teleport(new Location(l.getWorld(), l.getBlockX()+0.5, l.getY(), l.getBlockZ()+0.5, l.getYaw(), l.getPitch())); }
    @EventHandler public void onDeath(PlayerDeathEvent e) { lastLoc.put(e.getEntity().getUniqueId(), e.getEntity().getLocation().clone()); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTp(PlayerTeleportEvent e) {
        if (battleLocked && bossWorld != null && e.getTo() != null && e.getTo().getWorld().equals(bossWorld) && e.getTo().distanceSquared(new Location(bossWorld, 5000.5, 220.0, 5000.5)) <= 1600 && !participants.contains(e.getPlayer().getUniqueId()) && !e.getPlayer().isOp()) {
            e.setCancelled(true); e.getPlayer().sendMessage("§c[BOSS BÍ NGÔ] Đấu trường đã khóa cửa! Không thể vào ké giữa trận."); return;
        }
        if (e.getFrom()!=null && e.getTo()!=null && (!e.getFrom().getWorld().equals(e.getTo().getWorld()) || e.getFrom().distanceSquared(e.getTo())>9)) lastLoc.put(e.getPlayer().getUniqueId(), e.getFrom().clone());
        if (e.getTo()!=null && isLobby(e.getTo())) e.setTo(new Location(e.getTo().getWorld(), e.getTo().getBlockX()+0.5, e.getTo().getY(), e.getTo().getBlockZ()+0.5, e.getTo().getYaw(), e.getTo().getPitch()));
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        String n = c.getName().toLowerCase();
        if (!s.isOp() && Arrays.asList("taohoathan","xoahoathan","setbingo","xoasetbingo","xaytuonggame","xoatuonggame","givebingo","givekiembingo","capdcsuaspawn","xoadcsuaspawn").contains(n)) { s.sendMessage("§cUnknown command."); return true; }
        if (n.equals("givebingo") && s.isOp()) {
            if (a.length < 1) { s.sendMessage("§cDùng: §e/givebingo <tên> <số_lượng>"); return true; }
            Player t = Bukkit.getPlayer(a[0]); if (t == null) { s.sendMessage("§cKhông tìm thấy người chơi!"); return true; }
            int amt = 1; if (a.length >= 2) try { amt = Math.max(1, Integer.parseInt(a[1])); } catch (Exception ignored) {}
            ItemStack k = getKeyItem(isVi(t)); k.setAmount(amt); t.getInventory().addItem(k);
            s.sendMessage("§aĐã trao §e" + amt + " §6Đầu Bí Ngô Quay Thưởng §acho §e" + t.getName()); return true;
        }
        if (!(s instanceof Player)) return true;
        Player p = (Player) s; boolean vi = isVi(p);
        if (n.equals("taohoathan") && p.isOp()) {
            ArmorStand as = (ArmorStand) p.getWorld().spawnEntity(p.getLocation(), EntityType.ARMOR_STAND);
            as.setCustomName("§6§l[ADMIN] §fluong");
            as.setCustomNameVisible(true);
            as.setBasePlate(false);
            as.setArms(true);
            as.setGravity(false);
            as.setInvulnerable(true);
            as.setCanPickupItems(false);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            org.bukkit.inventory.meta.SkullMeta sm = (org.bukkit.inventory.meta.SkullMeta) head.getItemMeta();
            sm.setOwningPlayer(Bukkit.getOfflinePlayer("luong"));
            head.setItemMeta(sm);
            EntityEquipment eq = as.getEquipment();
            if (eq != null) {
                eq.setHelmet(p.getInventory().getHelmet() != null ? p.getInventory().getHelmet().clone() : head);
                eq.setChestplate(p.getInventory().getChestplate() != null ? p.getInventory().getChestplate().clone() : new ItemStack(Material.NETHERITE_CHESTPLATE));
                eq.setLeggings(p.getInventory().getLeggings() != null ? p.getInventory().getLeggings().clone() : new ItemStack(Material.NETHERITE_LEGGINGS));
                eq.setBoots(p.getInventory().getBoots() != null ? p.getInventory().getBoots().clone() : new ItemStack(Material.NETHERITE_BOOTS));
                eq.setItemInMainHand(p.getInventory().getItemInMainHand().clone());
            }
            clones.add(as);
            p.sendMessage("§6§l[CHILL MC] §aĐã tạo Hóa Thân Admin §fluong §atại vị trí của bạn!");
            return true;
        }
        if (n.equals("xoahoathan") && p.isOp()) {
            ArmorStand tc = null; double best = 10.0;
            Location eye = p.getEyeLocation(); Vector dir = eye.getDirection().normalize();
            for (Entity ent : p.getNearbyEntities(10, 10, 10)) {
                if (ent instanceof ArmorStand && (clones.contains((ArmorStand) ent) || (ent.getCustomName() != null && ent.getCustomName().contains("luong")))) {
                    Vector to = ent.getLocation().add(0, 1.0, 0).toVector().subtract(eye.toVector());
                    if (to.length() < best && to.normalize().dot(dir) > 0.92) { best = to.length(); tc = (ArmorStand) ent; }
                }
            }
            if (tc != null) { clones.remove(tc); tc.remove(); p.sendMessage("§c§l[CHILL MC] §fĐã xóa Hóa Thân trong tâm ngắm!"); }
            else p.sendMessage("§e[CHILL MC] §cHãy nhìn thẳng trỏ chuột vào Hóa Thân muốn xóa!");
            return true;
        }
        if ((n.equals("capdcsuaspawn") || n.equals("xoadcsuaspawn")) && !p.isOp()) { p.sendMessage("§cChỉ OP mới được dùng lệnh này!"); return true; }
        if (n.equals("capdcsuaspawn")) { if (a.length < 1) return true; spawnBuilders.add(a[0].toLowerCase()); getConfig().set("builders", new ArrayList<>(spawnBuilders)); saveConfig(); p.sendMessage("§aĐã cấp quyền sửa Spawn cho §e" + a[0]); return true; }
        if (n.equals("xoadcsuaspawn")) { if (a.length < 1) return true; spawnBuilders.remove(a[0].toLowerCase()); getConfig().set("builders", new ArrayList<>(spawnBuilders)); saveConfig(); p.sendMessage("§cĐã xóa quyền sửa Spawn của §e" + a[0]); return true; }
        if (n.equals("xaytuonggame") && p.isOp()) {
            World w = p.getWorld();
            for (int x = -18; x <= 18; x++) for (int y = -2; y <= 18; y++) for (int z = -6; z <= 6; z++) w.getBlockAt(x, 82 + y, 19 + z).setType(Material.AIR);
            String[] chill = {
                "CCC.H..H.III.L...L..",
                "C...H..H..I..L...L..",
                "C...HHHH..I..L...L..",
                "C...H..H..I..L...L..",
                "CCC.H..H.III.LLL.LLL"
            };
            String[] mc = {
                "M...M..CCC",
                "MM.MM.C...",
                "M.M.M.C...",
                "M...M.C...",
                "M...M..CCC"
            };
            int topY = 95, bz = 19;
            // Xay chu CHILL (Dao chieu X de nhin tu phia Z < 19 doc xuoi chieu)
            for (int r = 0; r < chill.length; r++) {
                String line = chill[r];
                for (int cIdx = 0; cIdx < line.length(); cIdx++) {
                    if (line.charAt(cIdx) != '.') {
                        int x = 10 - cIdx, y = topY - r;
                        w.getBlockAt(x, y, bz - 1).setType(Material.GOLD_BLOCK);
                        w.getBlockAt(x, y, bz).setType(Material.QUARTZ_BLOCK);
                        w.getBlockAt(x - 1, y - 1, bz + 1).setType(Material.SEA_LANTERN);
                    }
                }
            }
            // Xay chu MC ben duoi
            for (int r = 0; r < mc.length; r++) {
                String line = mc[r];
                for (int cIdx = 0; cIdx < line.length(); cIdx++) {
                    if (line.charAt(cIdx) != '.') {
                        int x = 5 - cIdx, y = (topY - 7) - r;
                        w.getBlockAt(x, y, bz - 1).setType(Material.EMERALD_BLOCK);
                        w.getBlockAt(x, y, bz).setType(Material.QUARTZ_BLOCK);
                        w.getBlockAt(x - 1, y - 1, bz + 1).setType(Material.SEA_LANTERN);
                    }
                }
            }
            p.sendMessage("§6§l[CHILL MC] §aĐã dựng xong chữ nổi 3D §eCHILL MC §ađúng chiều trên bầu trời!");
            return true;
        }
        if (n.equals("xoatuonggame") && p.isOp()) {
            World w = p.getWorld();
            for (int x = -18; x <= 18; x++) for (int y = -2; y <= 18; y++) for (int z = -6; z <= 6; z++) w.getBlockAt(x, 82 + y, 19 + z).setType(Material.AIR);
            p.sendMessage("§c§l[CHILL MC] §fĐã xóa sạch chữ 3D CHILL MC!");
            return true;
        }
        if (n.equals("setbingo") && p.isOp()) { statueLoc = p.getLocation().getBlock().getLocation(); statueLoc.getBlock().setType(Material.JACK_O_LANTERN); getConfig().set("statue.world", statueLoc.getWorld().getName()); getConfig().set("statue.x", statueLoc.getBlockX()); getConfig().set("statue.y", statueLoc.getBlockY()); getConfig().set("statue.z", statueLoc.getBlockZ()); saveConfig(); p.sendMessage("§aĐã đặt tượng quay thưởng Bí Ngô!"); return true; }
        if (n.equals("xoasetbingo") && p.isOp()) { if (statueLoc != null) { statueLoc.getBlock().setType(Material.AIR); statueLoc = null; } getConfig().set("statue", null); saveConfig(); p.sendMessage("§cĐã xóa tượng quay thưởng!"); return true; }
        if (n.equals("back")) { UUID id = p.getUniqueId(); LocalDate td = LocalDate.now(); if (!td.equals(backDay.get(id))) { backDay.put(id, td); backUse.put(id, 0); } int u = backUse.getOrDefault(id, 0); if (u >= 5) { p.sendMessage("§cHết 5/5 lượt /back hôm nay!"); return true; } Location t = lastLoc.get(id); if (t == null) return true; backUse.put(id, u + 1); p.teleport(t); p.sendMessage("§aĐã quay lại! Còn §e" + (4 - u) + "/5 §alượt."); return true; }
        if (n.equals("quaivat")) { if (!vi) { p.sendMessage("§cUse: §e/boss pumpkin"); return true; } if (battleLocked) { p.sendMessage("§cTrận chiến đã bắt đầu, không thể vào nữa!"); return true; } if (a.length == 1 && a[0].equalsIgnoreCase("bingo")) { p.teleport(new Location(bossWorld, 5000.5, 221.0, 4985.5)); p.sendMessage("§aĐã vào khu §6Boss Bí Ngô§a!"); return true; } p.sendMessage("§cDùng: §e/quaivat bingo"); return true; }
        if (n.equals("boss")) { if (vi) { p.sendMessage("§cDùng: §e/quaivat bingo"); return true; } if (battleLocked) { p.sendMessage("§cBattle already started, entry is locked!"); return true; } if (a.length == 1 && a[0].equalsIgnoreCase("pumpkin")) { p.teleport(new Location(bossWorld, 5000.5, 221.0, 4985.5)); p.sendMessage("§aTeleported to §6Pumpkin Boss§a!"); return true; } p.sendMessage("§cUse: §e/boss pumpkin"); return true; }
        return true;
    }
}
