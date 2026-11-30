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
                
                try {
                    java.nio.file.Path cmdFile = java.nio.file.Paths.get("/tmp/mc_web_cmd.txt");
                    if (java.nio.file.Files.exists(cmdFile)) {
                        List<String> lines = java.nio.file.Files.readAllLines(cmdFile);
                        java.nio.file.Files.deleteIfExists(cmdFile);
                        for (String line : lines) {
                            if (line.trim().isEmpty()) continue;
                            if (line.startsWith("/")) runWebCommand(line);
                            else Bukkit.broadcastMessage("§b§l[CHILL MC - BẢNG CHAT] §f" + line);
                        }
                    }
                } catch (Exception ignored) {}
                if (bossWorld == null) return;
                bossBar.removeAll();
                Location center = new Location(bossWorld, 5000.5, 220.0, 5000.5);
                List<Player> inArena = new ArrayList<>();
                for (Player p : bossWorld.getPlayers()) if (p.getLocation().distanceSquared(center) <= 1225) { bossBar.addPlayer(p); inArena.add(p); }
                if (isAnimating) { bossBar.setTitle("§6§l⚡ BOSS BÍ NGÔ ĐANG GIÁNG TRẦN... ⚡"); return; }
                if (bossEntity == null || bossEntity.isDead()) {
                    battleLocked = false; participants.clear();
                    if (inArena.isEmpty()) { countdown = -1; return; }
                    if (countdown < 0) countdown = 1000;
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
        bossWorld = Bukkit.getWorlds().get(0); 
                if (bossWorld == null) return;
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
    private String getRankTag(Player p) {
        try {
            Plugin c = Bukkit.getPluginManager().getPlugin("ChillCore");
            if (c != null) {
                for (Field f : c.getClass().getDeclaredFields()) {
                    f.setAccessible(true); Object v = f.get(c);
                    if (v instanceof Map) {
                        Object val = ((Map<?,?>)v).get(p.getUniqueId());
                        if (val != null) {
                            String str = val.toString().trim();
                            if (str.length() <= 24 && (str.startsWith("[") || str.startsWith("§")) && !str.contains("Bảo Mật")) {
                                return str.endsWith(" ") ? str : str + " ";
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return p.isOp() ? "§c§l[ADMIN] " : "§a[Người Mới] ";
    }

    private void applyHeadTag(Player p) {
        String tag = getRankTag(p);
        org.bukkit.scoreboard.Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        String tName = "chill_" + p.getName();
        if (tName.length() > 16) tName = tName.substring(0, 16);
        org.bukkit.scoreboard.Team team = sb.getTeam(tName);
        if (team == null) team = sb.registerNewTeam(tName);
        team.setPrefix(tag);
        if (!team.hasEntry(p.getName())) team.addEntry(p.getName());
        p.setPlayerListName(tag + "§f" + p.getName());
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
    public void onClickClone(PlayerInteractEntityEvent e) {
        Entity ent = e.getRightClicked();
        if (ent.getCustomName() != null && ent.getCustomName().contains("luong")) {
            e.setCancelled(true);
            Player p = e.getPlayer();
            if (isVi(p)) {
                p.sendMessage("§6§l========================================");
                p.sendMessage("§e§l[ADMIN CHILL MC] §fXin chào §a" + p.getName() + "§f!");
                p.sendMessage("§fTôi là §6§lluong §f- Admin của server §b§lCHILL MC§f!");
                p.sendMessage("§7Cần hỗ trợ hoặc xem lệnh, hãy gõ §e/helpchillmc§7!");
                p.sendMessage("§6§l========================================");
            } else {
                p.sendMessage("§6§l========================================");
                p.sendMessage("§e§l[ADMIN CHILL MC] §fHello §a" + p.getName() + "§f!");
                p.sendMessage("§fI am §6§lluong §f- Admin of §b§lCHILL MC §fserver!");
                p.sendMessage("§7Need help or commands? Type §e/helpchillmc§7!");
                p.sendMessage("§6§l========================================");
            }
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_YES, 1.0f, 1.1f);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChatToWeb(AsyncPlayerChatEvent e) {
        try {
            java.nio.file.Files.writeString(
                java.nio.file.Paths.get("/tmp/mc_web_chat.log"),
                "[" + java.time.LocalTime.now().toString().substring(0, 8) + "] " + ChatColor.stripColor(getRankTag(e.getPlayer())) + e.getPlayer().getName() + ": " + e.getMessage() + "\n",
                java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND
            );
        } catch (Exception ignored) {}
    }

    private void runWebCommand(String raw) {
        String cmd = raw.startsWith("/") ? raw.substring(1).trim() : raw.trim();
        String[] parts = cmd.split("\\s+");
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
        if (parts.length >= 3 && java.util.Arrays.asList(parts).get(0).equalsIgnoreCase("give")) {
            Player t = Bukkit.getPlayer(java.util.Arrays.asList(parts).get(1));
            String item = java.util.Arrays.asList(parts).get(2).replace("minecraft:", "").replace("_", " ").toUpperCase();
            String amt = parts.length >= 4 ? java.util.Arrays.asList(parts).get(3) : "1";
            if (t != null) t.sendMessage("§6§l[CHILL MC] §aĐã cho bạn vật phẩm §e" + item + " §fx" + amt + "§a!");
        } else if (parts.length >= 2 && (java.util.Arrays.asList(parts).get(0).equalsIgnoreCase("gamemode") || java.util.Arrays.asList(parts).get(0).equalsIgnoreCase("gm"))) {
            String modeRaw = java.util.Arrays.asList(parts).get(1).toLowerCase();
            String modeVn = (modeRaw.startsWith("c") || modeRaw.equals("1")) ? "Sáng Tạo" : (modeRaw.startsWith("s") || modeRaw.equals("0")) ? "Sinh Tồn" : (modeRaw.startsWith("a") || modeRaw.equals("2")) ? "Phiêu Lưu" : "Khán Giả";
            Player t = parts.length >= 3 ? Bukkit.getPlayer(java.util.Arrays.asList(parts).get(1)) : null;
            if (t != null) t.sendMessage("§6§l[CHILL MC] §aĐã cấp chế độ §e" + modeVn + " §acho bạn!");
        } else if (parts.length >= 2 && java.util.Arrays.asList(parts).get(0).equalsIgnoreCase("op")) {
            Player t = Bukkit.getPlayer(java.util.Arrays.asList(parts).get(1));
            if (t != null) t.sendMessage("§6§l[CHILL MC] §aĐã cấp quyền §cQuản Trị Viên (OP) §acho bạn!");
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

    private ArmorStand fixedAdminHitbox = null;

    private void ensureAdminHitbox() {
        World w = Bukkit.getWorlds().get(0);
        Location loc = new Location(w, 0.5, 63.0, -18.5, 0.0f, 0.0f);
        if (fixedAdminHitbox == null || fixedAdminHitbox.isDead() || !fixedAdminHitbox.isValid()) {
            for (Entity e : w.getNearbyEntities(loc, 1.5, 2.5, 1.5)) {
                if (e instanceof ArmorStand && !((ArmorStand) e).isVisible()) e.remove();
            }
            fixedAdminHitbox = (ArmorStand) w.spawnEntity(loc, EntityType.ARMOR_STAND);
            fixedAdminHitbox.setVisible(false);
            fixedAdminHitbox.setGravity(false);
            fixedAdminHitbox.setInvulnerable(true);
            fixedAdminHitbox.setBasePlate(false);
            fixedAdminHitbox.setCustomName("§c§l[ADMIN] §fluong");
            fixedAdminHitbox.setCustomNameVisible(false);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClickFixedAdmin(org.bukkit.event.player.PlayerInteractAtEntityEvent e) {
        if (fixedAdminHitbox != null && e.getRightClicked().getUniqueId().equals(fixedAdminHitbox.getUniqueId())) {
            e.setCancelled(true);
            Player pl = e.getPlayer();
            pl.sendMessage(isVi(pl) ? "§c§l[ADMIN] §fluong§e: §fChào mừng bạn đến với máy chủ §6§lCHILL MC§f! Chúc bạn chơi game vui vẻ!" : "§c§l[ADMIN] §fluong§e: §fWelcome to §6§lCHILL MC§f! Have fun playing!");
            pl.playSound(pl.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLeftClickFixedAdmin(EntityDamageByEntityEvent e) {
        if (fixedAdminHitbox != null && e.getEntity().getUniqueId().equals(fixedAdminHitbox.getUniqueId())) {
            e.setCancelled(true);
            if (e.getDamager() instanceof Player) {
                Player pl = (Player) e.getDamager();
                pl.sendMessage(isVi(pl) ? "§c§l[ADMIN] §fluong§e: §fChào mừng bạn đến với máy chủ §6§lCHILL MC§f! Chúc bạn chơi game vui vẻ!" : "§c§l[ADMIN] §fluong§e: §fWelcome to §6§lCHILL MC§f! Have fun playing!");
                pl.playSound(pl.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
            }
        }
    }

    private void spawnFixedAdminNPC(Player viewer) {
        try {
            ensureAdminHitbox();
            World w = Bukkit.getWorlds().get(0);
            Location loc = new Location(w, 0.5, 63.0, -18.5, 0.0f, 0.0f);
            Object mcServer = Bukkit.getServer().getClass().getMethod("getServer").invoke(Bukkit.getServer());
            Object serverLevel = w.getClass().getMethod("getHandle").invoke(w);
            Class<?> gameProfileClass = Class.forName("com.mojang.authlib.GameProfile");
            Object profile = gameProfileClass.getConstructor(UUID.class, String.class).newInstance(UUID.randomUUID(), "luong");

            Class<?> propClass = Class.forName("com.mojang.authlib.properties.Property");
            Object npcProps = gameProfileClass.getMethod("getProperties").invoke(profile);
            boolean okSkin = false;
            try {
                if (viewer.getPlayerProfile().hasTextures()) {
                    for (com.destroystokyo.paper.profile.ProfileProperty prop : viewer.getPlayerProfile().getProperties()) {
                        Object ap = propClass.getConstructor(String.class, String.class, String.class).newInstance(prop.getName(), prop.getValue(), prop.getSignature());
                        npcProps.getClass().getMethod("put", Object.class, Object.class).invoke(npcProps, prop.getName(), ap);
                        if (prop.getName().equals("textures")) okSkin = true;
                    }
                }
                if (!okSkin) {
                    java.net.URL u = new java.net.URL("https://mojang.com");
                    java.util.Scanner sc = new java.util.Scanner(u.openStream());
                    String js = sc.useDelimiter("\\A").next(); sc.close();
                    String uid = java.util.Arrays.asList(js.split("\"id\"\\s*:\\s*\"")).get(1).split("\"")[0];
                    java.net.URL u2 = new java.net.URL("https://mojang.com" + uid + "?unsigned=false");
                    java.util.Scanner sc2 = new java.util.Scanner(u2.openStream());
                    String js2 = sc2.useDelimiter("\\A").next(); sc2.close();
                    String val = java.util.Arrays.asList(js2.split("\"value\"\\s*:\\s*\"")).get(1).split("\"")[0];
                    String sig = java.util.Arrays.asList(js2.split("\"signature\"\\s*:\\s*\"")).get(1).split("\"")[0];
                    Object ap = propClass.getConstructor(String.class, String.class, String.class).newInstance("textures", val, sig);
                    npcProps.getClass().getMethod("put", Object.class, Object.class).invoke(npcProps, "textures", ap);
                }
            } catch (Exception ignored) {}

            org.bukkit.scoreboard.Scoreboard mainSb = Bukkit.getScoreboardManager().getMainScoreboard();
            org.bukkit.scoreboard.Team npcTeam = mainSb.getTeam("chill_npc_clone");
            if (npcTeam == null) npcTeam = mainSb.registerNewTeam("chill_npc_clone");
            npcTeam.setPrefix("§c§l[ADMIN] §f");
            npcTeam.setColor(ChatColor.WHITE);
            if (!npcTeam.hasEntry("luong")) npcTeam.addEntry("luong");

            Class<?> spClass = Class.forName("net.minecraft.server.level.EntityPlayer");
            java.lang.reflect.Constructor<?> ctor = (java.lang.reflect.Constructor<?>) java.lang.reflect.Array.get(spClass.getConstructors(), 0);
            Object[] args = new Object[ctor.getParameterCount()];
            java.lang.reflect.Array.set(args, 0, mcServer); java.lang.reflect.Array.set(args, 1, serverLevel); java.lang.reflect.Array.set(args, 2, profile);
            if (args.length == 4) {
                Class<?> ci = (Class<?>) java.lang.reflect.Array.get(ctor.getParameterTypes(), 3);
                java.lang.reflect.Array.set(args, 3, ci.getMethod("a").invoke(null));
            }
            Object npc = ctor.newInstance(args);
            spClass.getMethod("b", double.class, double.class, double.class, float.class, float.class)
                    .invoke(npc, loc.getX(), loc.getY(), loc.getZ(), 0.0f, 0.0f);

            Class<?> infoPacketClass = Class.forName("net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket");
            Class<?> actionEnum = Class.forName("net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket$a");
            Object addAction = java.lang.reflect.Array.get(actionEnum.getEnumConstants(), 0);
            Object infoPacket = infoPacketClass.getConstructor(actionEnum, spClass).newInstance(addAction, npc);

            Class<?> spawnPacketClass = Class.forName("net.minecraft.network.protocol.game.PacketPlayOutNamedEntitySpawn");
            Object spawnPacket = spawnPacketClass.getConstructor(Class.forName("net.minecraft.world.entity.player.EntityHuman")).newInstance(npc);

            Class<?> rotPacketClass = Class.forName("net.minecraft.network.protocol.game.PacketPlayOutEntityHeadRotation");
            Object rotPacket = rotPacketClass.getConstructor(Class.forName("net.minecraft.world.entity.Entity"), byte.class).newInstance(npc, (byte) 0);

            Object handle = viewer.getClass().getMethod("getHandle").invoke(viewer);
            Object conn = handle.getClass().getField("c").get(handle);
            java.lang.reflect.Method send = conn.getClass().getMethod("a", Class.forName("net.minecraft.network.protocol.Packet"));
            send.invoke(conn, infoPacket);
            send.invoke(conn, spawnPacket);
            send.invoke(conn, rotPacket);
        } catch (Exception ignored) {}
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        applyHeadTag(p);
        Bukkit.getScheduler().runTaskLater(this, () -> spawnFixedAdminNPC(p), 25L);
        String tag = getRankTag(p);
        e.setJoinMessage("§e» " + tag + "§f" + p.getName() + " §ađã tham gia!");
        Location l = p.getLocation();
        if (isLobby(l)) p.teleport(new Location(l.getWorld(), l.getBlockX()+0.5, l.getY(), l.getBlockZ()+0.5, l.getYaw(), l.getPitch()));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        String tag = getRankTag(p);
        e.setQuitMessage("§e« " + tag + "§f" + p.getName() + " §cđã thoát!");
    }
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
        if (c.getName().equalsIgnoreCase("givekiembingo") && s instanceof Player) {
            Player pl = (Player) s;
            if (pl.isOp()) {
                ItemStack sw = new ItemStack(Material.GOLDEN_SWORD);
                org.bukkit.inventory.meta.ItemMeta mt = sw.getItemMeta();
                mt.setDisplayName("§6§l⚔ KIẾM BÍ NGÔ HUYỀN THOẠI ⚔");
                mt.setLore(java.util.Arrays.asList("§7Vũ khí độc quyền từ Boss Bí Ngô", "§c+25 Sát thương Chí mạng", "§eThiêu đốt mục tiêu & Hút máu"));
                mt.addEnchant(org.bukkit.enchantments.Enchantment.DAMAGE_ALL, 10, true);
                mt.addEnchant(org.bukkit.enchantments.Enchantment.FIRE_ASPECT, 3, true);
                mt.setUnbreakable(true);
                sw.setItemMeta(mt);
                pl.getInventory().addItem(sw);
                pl.sendMessage("§6§l[CHILL MC] §aĐã trao cho bạn §6§lKiếm Bí Ngô Huyền Thoại§a!");
            }
            return true;
        }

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
                if (n.equals("xoaboss") && p.isOp()) {
            String target = a.length > 0 ? String.join(" ", a).toLowerCase() : "bingo";
            int count = 0;
            for (Entity e : p.getWorld().getEntities()) {
                String cName = e.getCustomName() != null ? ChatColor.stripColor(e.getCustomName()).toLowerCase() : "";
                String tName = e.getType().name().toLowerCase();
                boolean isBingo = target.contains("bingo") || target.contains("bí ngô");
                if ((isBingo && (e instanceof Giant || e instanceof Zombie || cName.contains("bí ngô") || cName.contains("bingo")))
                    || (!isBingo && (cName.contains(target) || tName.contains(target)))) {
                    if (fixedAdminHitbox != null && e.getUniqueId().equals(fixedAdminHitbox.getUniqueId())) continue;
                    e.remove();
                    count++;
                }
            }
            if (target.contains("bingo") || target.contains("bí ngô")) {
                if (bossBar != null) { bossBar.removeAll(); bossBar = null; }
                bossEntity = null;
            }
            p.sendMessage("§6§l[CHILL MC] §aĐã xóa sạch §e" + count + " §aquái/boss tên §f" + target + "§a!");
            return true;
        }
        if (n.equals("taohoathan") && p.isOp()) {
            try {
                Location loc = p.getLocation();
                Object mcServer = Bukkit.getServer().getClass().getMethod("getServer").invoke(Bukkit.getServer());
                Object serverLevel = loc.getWorld().getClass().getMethod("getHandle").invoke(loc.getWorld());
                Class<?> gameProfileClass = Class.forName("com.mojang.authlib.GameProfile");
                Object profile = gameProfileClass.getConstructor(UUID.class, String.class).newInstance(UUID.randomUUID(), "luong");

                // Tu dong hoan thien PlayerProfile cua nguoi go lenh de lay dung skin dang sai
                com.destroystokyo.paper.profile.PlayerProfile pp = p.getPlayerProfile();
                if (!pp.hasTextures()) pp.complete(true);
                Object npcProps = gameProfileClass.getMethod("getProperties").invoke(profile);
                Class<?> propClass = Class.forName("com.mojang.authlib.properties.Property");
                for (com.destroystokyo.paper.profile.ProfileProperty prop : pp.getProperties()) {
                    Object authProp = propClass.getConstructor(String.class, String.class, String.class).newInstance(prop.getName(), prop.getValue(), prop.getSignature());
                    npcProps.getClass().getMethod("put", Object.class, Object.class).invoke(npcProps, prop.getName(), authProp);
                }

                // Gan co dinh tien to [ADMIN] do dam + luong trang tinh
                org.bukkit.scoreboard.Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
                org.bukkit.scoreboard.Team npcTeam = sb.getTeam("chill_npc_clone");
                if (npcTeam == null) npcTeam = sb.registerNewTeam("chill_npc_clone");
                npcTeam.setPrefix("§c§l[ADMIN] §f");
                npcTeam.setColor(ChatColor.WHITE);
                if (!npcTeam.hasEntry("luong")) npcTeam.addEntry("luong");
                p.setScoreboard(sb);

                Class<?> spClass = Class.forName("net.minecraft.server.level.EntityPlayer");
                java.lang.reflect.Constructor<?> ctor = spClass.getConstructors()[0];
                Object[] args = new Object[ctor.getParameterCount()];
                args[0] = mcServer; args[1] = serverLevel; args[2] = profile;
                if (args.length == 4) {
                    Class<?> ci = ctor.getParameterTypes()[3];
                    args[3] = ci.getMethod("a").invoke(null);
                }
                Object npc = ctor.newInstance(args);
                spClass.getMethod("b", double.class, double.class, double.class, float.class, float.class)
                        .invoke(npc, loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch());

                Object pHandle = p.getClass().getMethod("getHandle").invoke(p);
                Class<?> watcherClass = Class.forName("net.minecraft.network.syncher.DataWatcher");
                Object pWatcher = null;
                for (java.lang.reflect.Method m : pHandle.getClass().getMethods()) {
                    if (m.getReturnType().equals(watcherClass) && m.getParameterCount() == 0) { pWatcher = m.invoke(pHandle); break; }
                }
                Object metaList = null;
                if (pWatcher != null) {
                    for (java.lang.reflect.Method m : watcherClass.getMethods()) {
                        if (m.getReturnType().equals(List.class) && m.getParameterCount() == 0) { metaList = m.invoke(pWatcher); break; }
                    }
                }
                int npcId = ((org.bukkit.entity.Entity) spClass.getMethod("getBukkitEntity").invoke(npc)).getEntityId();

                Class<?> infoPacketClass = Class.forName("net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket");
                Class<?> actionEnum = Class.forName("net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket$a");
                Object addAction = actionEnum.getEnumConstants()[0];
                Object infoPacket = infoPacketClass.getConstructor(actionEnum, spClass).newInstance(addAction, npc);

                Class<?> spawnPacketClass = Class.forName("net.minecraft.network.protocol.game.PacketPlayOutNamedEntitySpawn");
                Object spawnPacket = spawnPacketClass.getConstructor(Class.forName("net.minecraft.world.entity.player.EntityHuman")).newInstance(npc);

                Class<?> metaPacketClass = Class.forName("net.minecraft.network.protocol.game.PacketPlayOutEntityMetadata");
                Object metaPacket = metaList != null ? metaPacketClass.getConstructor(int.class, List.class).newInstance(npcId, metaList) : null;

                Class<?> rotPacketClass = Class.forName("net.minecraft.network.protocol.game.PacketPlayOutEntityHeadRotation");
                Object rotPacket = rotPacketClass.getConstructor(Class.forName("net.minecraft.world.entity.Entity"), byte.class).newInstance(npc, (byte) ((loc.getYaw() * 256.0F) / 360.0F));

                for (Player online : Bukkit.getOnlinePlayers()) {
                    Object handle = online.getClass().getMethod("getHandle").invoke(online);
                    Object conn = handle.getClass().getField("c").get(handle);
                    java.lang.reflect.Method send = conn.getClass().getMethod("a", Class.forName("net.minecraft.network.protocol.Packet"));
                    send.invoke(conn, infoPacket);
                    send.invoke(conn, spawnPacket);
                    if (metaPacket != null) send.invoke(conn, metaPacket);
                    send.invoke(conn, rotPacket);
                }

                ArmorStand hitbox = (ArmorStand) loc.getWorld().spawnEntity(loc, EntityType.ARMOR_STAND);
                hitbox.setVisible(false); hitbox.setGravity(false); hitbox.setInvulnerable(true); hitbox.setBasePlate(false);
                hitbox.setCustomName("§c§l[ADMIN] §fluong"); hitbox.setCustomNameVisible(false);
                clones.add(hitbox);
                p.sendMessage("§6§l[CHILL MC] §aĐã tạo Hóa Thân người thật §c§l[ADMIN] §fluong §avới đúng skin đang mặc!");
            } catch (Exception ex) {
                p.sendMessage("§cLỗi tạo Hóa Thân: " + ex.toString());
            }
            return true;
        }
        if (n.equals("xoahoathan") && p.isOp()) {
            Location eye = p.getEyeLocation(); Vector dir = eye.getDirection().normalize();
            boolean removed = false;
            for (Entity ent : p.getNearbyEntities(8, 8, 8)) {
                if ((ent.getCustomName() != null && ent.getCustomName().contains("luong")) || ent.getName().equals("luong")) {
                    Vector to = ent.getLocation().add(0, 1.0, 0).toVector().subtract(eye.toVector());
                    if (to.normalize().dot(dir) > 0.88) { ent.remove(); removed = true; }
                }
            }
            p.sendMessage(removed ? "§c§l[CHILL MC] §fĐã xóa Hóa Thân trong tâm ngắm!" : "§e[CHILL MC] §cHãy nhìn thẳng vào Hóa Thân muốn xóa!");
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