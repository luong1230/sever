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
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.*;

public class ChillBoss extends JavaPlugin implements Listener {
    private World bossWorld;
    private Zombie bossEntity;
    private BossBar bossBar;
    private Location statueLoc;
    private final double MAX_HP = 5000.0;
    private final Set<String> spawnBuilders = new HashSet<>();
    private final Map<UUID, Double> dmgMap = new HashMap<>();
    private final Map<UUID, Long> skillCd = new HashMap<>();
    private final Map<UUID, Location> lastLoc = new HashMap<>();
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
        setupArena();
        bossBar = Bukkit.createBossBar("§6§lBOSS BÍ NGÔ §c(5000/5000 ❤)", BarColor.YELLOW, BarStyle.SEGMENTED_10);
        startLoop();
    }

    private void startLoop() {
        new BukkitRunnable() {
            int t = 0;
            public void run() {
                if (bossWorld == null) return;
                bossBar.removeAll();
                for (Player p : bossWorld.getPlayers()) bossBar.addPlayer(p);
                if (bossEntity == null || bossEntity.isDead()) {
                    bossBar.setTitle("§eBoss Bí Ngô hồi sinh sau giây lát..."); bossBar.setProgress(0);
                    if (t % 10 == 0) spawnBoss();
                } else {
                    double hp = Math.max(0, bossEntity.getHealth());
                    bossBar.setProgress(Math.min(1.0, hp / MAX_HP));
                    bossBar.setTitle("§6§lBOSS BÍ NGÔ §c(" + (int)hp + "/5000 ❤)");
                    if (t % 15 == 0 && !bossWorld.getPlayers().isEmpty() && bossWorld.getEntitiesByClass(Zombie.class).size() < 7) {
                        for (int i = 0; i < 3; i++) {
                            Zombie m = (Zombie) bossWorld.spawnEntity(bossEntity.getLocation().add((i-1)*2, 0, 1), EntityType.ZOMBIE);
                            m.setAdult(); m.setCustomName("§eĐàn Em Bí Ngô"); m.setCustomNameVisible(true);
                            m.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(40.0); m.setHealth(40.0);
                            m.getEquipment().setHelmet(new ItemStack(Material.CARVED_PUMPKIN));
                            m.getEquipment().setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
                            m.getEquipment().setItemInMainHand(new ItemStack(Material.STONE_SWORD));
                        }
                    }
                }
                t++;
            }
        }.runTaskTimer(this, 20L, 20L);
    }
    private boolean isVi(Player p) {
        try {
            Plugin c = Bukkit.getPluginManager().getPlugin("ChillCore");
            if (c != null) for (Field f : c.getClass().getDeclaredFields()) {
                f.setAccessible(true); Object v = f.get(c);
                if (v instanceof Map) { Object l = ((Map<?,?>)v).get(p.getUniqueId()); if (l != null) return !l.toString().toLowerCase().contains("en"); }
            }
        } catch (Exception ignored) {}
        return !p.getLocale().toLowerCase().startsWith("en");
    }

    private void setupArena() {
        bossWorld = Bukkit.getWorlds().get(0);
        if (bossWorld == null) return;
        int y = 220;
        for (int dx = -22; dx <= 22; dx++) for (int dz = -22; dz <= 22; dz++) {
            int x = 5000 + dx, z = 5000 + dz;
            double d = Math.sqrt(dx*dx + dz*dz);
            if (d <= 20) {
                bossWorld.getBlockAt(x, y, z).setType((dx+dz)%2==0 ? Material.SMOOTH_STONE : Material.COBBLESTONE);
                for (int h = 1; h <= 6; h++) bossWorld.getBlockAt(x, y+h, z).setType(Material.AIR);
            } else if (d <= 21.5) {
                bossWorld.getBlockAt(x, y+1, z).setType(Material.NETHER_BRICK_FENCE);
                bossWorld.getBlockAt(x, y+2, z).setType(Math.abs(dx)%4==0 ? Material.JACK_O_LANTERN : Material.AIR);
            }
        }
        spawnBoss();
    }
    private void spawnBoss() {
        if (bossWorld == null) return;
        if (bossEntity != null && !bossEntity.isDead()) bossEntity.remove();
        dmgMap.clear();
        bossEntity = (Zombie) bossWorld.spawnEntity(new Location(bossWorld, 5000.5, 221.0, 5008.5), EntityType.ZOMBIE);
        bossEntity.setAdult(); bossEntity.setCustomName("§6§lBOSS BÍ NGÔ"); bossEntity.setCustomNameVisible(true); bossEntity.setRemoveWhenFarAway(false);
        bossEntity.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(MAX_HP); bossEntity.setHealth(MAX_HP);
        bossEntity.getEquipment().setHelmet(new ItemStack(Material.JACK_O_LANTERN));
        bossEntity.getEquipment().setChestplate(new ItemStack(Material.GOLDEN_CHESTPLATE));
        bossEntity.getEquipment().setLeggings(new ItemStack(Material.GOLDEN_LEGGINGS));
        bossEntity.getEquipment().setBoots(new ItemStack(Material.GOLDEN_BOOTS));
        bossEntity.getEquipment().setItemInMainHand(new ItemStack(Material.GOLDEN_AXE));
    }

    private ItemStack makeItem(Material mat, String name, List<String> lore, boolean glow) {
        ItemStack it = new ItemStack(mat); ItemMeta m = it.getItemMeta();
        m.setDisplayName(name); m.setLore(lore);
        if (glow) m.addEnchant(Enchantment.MENDING, 1, true);
        it.setItemMeta(m); return it;
    }

    private ItemStack getKeyItem(boolean vi) {
        return makeItem(Material.JACK_O_LANTERN, vi ? "§6§lĐầu Bí Ngô Quay Thưởng" : "§6§lLucky Pumpkin Head",
            Arrays.asList(vi ? "§7Chuột phải vào tượng Bí Ngô Spawn để quay" : "§7Right-click Spawn Pumpkin Statue to spin", vi ? "§cKhông thể đặt xuống đất" : "§cCannot be placed"), true);
    }
    private void giveReward(Player p, int bonus) {
        boolean vi = isVi(p); int roll = new Random().nextInt(100) + bonus;
        if (roll >= 95) { p.getInventory().addItem(getKeyItem(vi)); p.sendMessage(vi ? "§6§l[QUÀ] §eBạn nhận được §6Đầu Bí Ngô Quay Thưởng§e!" : "§6§l[REWARD] §eYou got §6Lucky Pumpkin Head§e!"); }
        else if (roll >= 75) { p.getInventory().addItem(makeItem(Material.CARVED_PUMPKIN, vi ? "§d§lĐầu Bí Ngô Kĩ Năng" : "§d§lSkill Pumpkin Head", Arrays.asList(vi ? "§aChuột phải: Nhảy cao 3 block + Chạy nhanh II + 5 Tim (20s)" : "§aRight-click: Jump 3 blocks + Speed II + 5 Hearts (20s)", vi ? "§eHồi chiêu: 30s | Dùng vô hạn" : "§eCooldown: 30s | Unlimited uses", vi ? "§cKhông thể đặt xuống đất" : "§cCannot be placed"), true)); p.sendMessage(vi ? "§6§l[QUÀ] §eBạn nhận được §dĐầu Bí Ngô Kĩ Năng§e!" : "§6§l[REWARD] §eYou got §dSkill Pumpkin Head§e!"); }
        else if (roll >= 55) { p.getInventory().addItem(makeItem(Material.PAPER, vi ? "§a§lGiấy Tiền 1000$" : "§a§l1000$ Banknote", Collections.singletonList(vi ? "§7Chuột phải nhận 1000$" : "§7Right-click for 1000$"), true)); p.sendMessage(vi ? "§6§l[QUÀ] §eBạn nhận được §aGiấy Tiền 1000$§e!" : "§6§l[REWARD] §eYou got §a1000$ Banknote§e!"); }
        else if (roll >= 38) { p.getInventory().addItem(makeItem(Material.PAPER, vi ? "§2§lGiấy Tiền 500$" : "§2§l500$ Banknote", Collections.singletonList(vi ? "§7Chuột phải nhận 500$" : "§7Right-click for 500$"), false)); p.sendMessage(vi ? "§6§l[QUÀ] §eBạn nhận được §2Giấy Tiền 500$§e!" : "§6§l[REWARD] §eYou got §2500$ Banknote§e!"); }
        else if (roll >= 22) { p.getInventory().addItem(makeItem(Material.WOODEN_SHOVEL, vi ? "§e§lXẻng Đào Mộ" : "§e§lGrave Digger Shovel", Collections.singletonList(vi ? "§7Xẻng gỗ cổ xưa" : "§7Ancient wooden shovel"), true)); p.sendMessage(vi ? "§6§l[QUÀ] §eBạn nhận được §eXẻng Đào Mộ§e!" : "§6§l[REWARD] §eYou got §eGrave Digger Shovel§e!"); }
        else if (roll >= 10) { p.getInventory().addItem(makeItem(Material.ROTTEN_FLESH, vi ? "§4Thịt Thối Độc Hại" : "§4Cursed Rotten Flesh", Collections.singletonList(vi ? "§7Món quà xui xẻo" : "§7Unlucky drop"), false)); p.sendMessage(vi ? "§6§l[QUÀ] §cXui rồi! Bạn nhận được §4Thịt Thối§c!" : "§6§l[REWARD] §cUnlucky! You got §4Rotten Flesh§c!"); }
        else { p.sendMessage(vi ? "§6§l[QUÀ] §7Chúc may mắn lần sau!" : "§6§l[REWARD] §7Better luck next time!"); }
    }
    @EventHandler
    public void onBossHit(EntityDamageByEntityEvent e) {
        if (bossEntity != null && e.getEntity().equals(bossEntity) && e.getDamager() instanceof Player) {
            Player p = (Player) e.getDamager(); dmgMap.put(p.getUniqueId(), dmgMap.getOrDefault(p.getUniqueId(), 0.0) + e.getFinalDamage());
        }
        if (e.getDamager() instanceof Zombie && e.getEntity() instanceof Player && e.getDamager().getWorld().equals(bossWorld)) e.setDamage(1.0);
    }

    @EventHandler
    public void onBossKill(EntityDeathEvent e) {
        if (bossEntity != null && e.getEntity().equals(bossEntity)) {
            List<Map.Entry<UUID, Double>> top = new ArrayList<>(dmgMap.entrySet());
            top.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
            String[] slot = new String[]{"---", "---", "---", "---", "---"}; int[] order = new int[]{2, 1, 3, 4, 0};
            for (int i = 0; i < Math.min(5, top.size()); i++) {
                Player p = Bukkit.getPlayer(top.get(i).getKey()); String name = p != null ? p.getName() : "Unknown";
                slot[order[i]] = "§e#" + (i+1) + " §f" + name + " : §c" + top.get(i).getValue().intValue();
                if (i < 3 && p != null) giveReward(p, i == 0 ? 25 : i == 1 ? 12 : 0);
            }
            Bukkit.broadcastMessage("§6§l================ [ BẢNG XẾP HẠNG BOSS BÍ NGÔ ] ================");
            Bukkit.broadcastMessage(slot[0] + "  |  " + slot[1] + "  |  " + slot[2] + "  |  " + slot[3] + "  |  " + slot[4]);
            Bukkit.broadcastMessage("§6§l===============================================================");
        }
    }
    private boolean isLobbyOrSpawn(Location loc) {
        if (loc == null || loc.getWorld() == null) return false;
        String wn = loc.getWorld().getName().toLowerCase();
        if (wn.contains("lobby")) return true;
        return loc.distanceSquared(loc.getWorld().getSpawnLocation()) <= 900;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSpawnPlace(BlockPlaceEvent e) {
        ItemMeta m = e.getItemInHand().getItemMeta();
        if (m != null && m.hasDisplayName() && (m.getDisplayName().contains("Bí Ngô") || m.getDisplayName().contains("Pumpkin Head"))) {
            e.setCancelled(true); return;
        }
        if (isLobbyOrSpawn(e.getBlock().getLocation())) {
            if (spawnBuilders.contains(e.getPlayer().getName().toLowerCase())) e.setCancelled(false);
            else { e.setCancelled(true); e.getPlayer().sendMessage("§cBạn chưa được cấp quyền sửa khu vực Spawn!"); }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSpawnBreak(BlockBreakEvent e) {
        if (isLobbyOrSpawn(e.getBlock().getLocation())) {
            if (spawnBuilders.contains(e.getPlayer().getName().toLowerCase())) e.setCancelled(false);
            else { e.setCancelled(true); e.getPlayer().sendMessage("§cBạn chưa được cấp quyền sửa khu vực Spawn!"); }
        }
    }

    @EventHandler public void onJoin(PlayerJoinEvent e) {
        Location l = e.getPlayer().getLocation();
        if (l.getWorld() != null && l.getWorld().getName().toLowerCase().contains("lobby")) e.getPlayer().teleport(new Location(l.getWorld(), l.getBlockX()+0.5, l.getY(), l.getBlockZ()+0.5, l.getYaw(), l.getPitch()));
    }
    @EventHandler public void onDeath(PlayerDeathEvent e) { lastLoc.put(e.getEntity().getUniqueId(), e.getEntity().getLocation().clone()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTp(PlayerTeleportEvent e) {
        if (e.getFrom()!=null && e.getTo()!=null) {
            if (!e.getFrom().getWorld().equals(e.getTo().getWorld()) || e.getFrom().distanceSquared(e.getTo())>9) lastLoc.put(e.getPlayer().getUniqueId(), e.getFrom().clone());
            if (e.getTo().getWorld()!=null && e.getTo().getWorld().getName().toLowerCase().contains("lobby")) e.setTo(new Location(e.getTo().getWorld(), e.getTo().getBlockX()+0.5, e.getTo().getY(), e.getTo().getBlockZ()+0.5, e.getTo().getYaw(), e.getTo().getPitch()));
        }
    }
    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (e.getClickedBlock() != null && statueLoc != null && e.getClickedBlock().getLocation().equals(statueLoc)) {
            e.setCancelled(true); ItemStack hand = p.getInventory().getItemInMainHand();
            if (hand.hasItemMeta() && (hand.getItemMeta().getDisplayName().contains("Quay Thưởng") || hand.getItemMeta().getDisplayName().contains("Lucky Pumpkin"))) {
                hand.setAmount(hand.getAmount() - 1); giveReward(p, 15);
            } else p.sendMessage(isVi(p) ? "§e[TƯỢNG BÍ NGÔ] §fCầm §6Đầu Bí Ngô Quay Thưởng §fvà bấm vào tượng!" : "§e[PUMPKIN STATUE] §fHold §6Lucky Pumpkin Head §fand click!");
            return;
        }
        if (e.getItem() == null || !e.getItem().hasItemMeta()) return;
        String dn = e.getItem().getItemMeta().getDisplayName();
        if (dn.contains("Kĩ Năng") || dn.contains("Skill Pumpkin")) {
            e.setCancelled(true); long now = System.currentTimeMillis(); long left = (skillCd.getOrDefault(p.getUniqueId(), 0L) - now) / 1000;
            if (left > 0) { p.sendMessage("§cHồi chiêu: §e" + left + "s"); return; }
            skillCd.put(p.getUniqueId(), now + 30000L);
            p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP, 400, 2)); p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 400, 1)); p.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 400, 2));
            p.setHealth(Math.min(p.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue(), p.getHealth() + 10.0));
            p.sendMessage("§d§l[KĨ NĂNG BÍ NGÔ] §aĐã kích hoạt trong 20 giây!");
        } else if (dn.contains("1000$") || dn.contains("500$")) {
            e.setCancelled(true); String amt = dn.contains("1000$") ? "1000" : "500"; e.getItem().setAmount(e.getItem().getAmount() - 1);
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "eco give " + p.getName() + " " + amt);
            p.sendMessage("§a§l[CHILL MC] §fBạn đã đổi thành công §e" + amt + "$§f!");
        }
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        if (!(s instanceof Player)) return true;
        Player p = (Player) s; String n = c.getName().toLowerCase(); boolean vi = isVi(p);
        if (n.equals("capdcsuaspawn") && p.isOp()) {
            if (a.length < 1) { p.sendMessage("§cDùng: §e/capdcsuaspawn <tên>"); return true; }
            spawnBuilders.add(a[0].toLowerCase()); getConfig().set("builders", new ArrayList<>(spawnBuilders)); saveConfig();
            p.sendMessage("§a§l[CHILL MC] §fĐã cấp quyền sửa Spawn cho §e" + a[0] + "§f!"); return true;
        }
        if (n.equals("xoadcsuaspawn") && p.isOp()) {
            if (a.length < 1) { p.sendMessage("§cDùng: §e/xoadcsuaspawn <tên>"); return true; }
            spawnBuilders.remove(a[0].toLowerCase()); getConfig().set("builders", new ArrayList<>(spawnBuilders)); saveConfig();
            p.sendMessage("§c§l[CHILL MC] §fĐã xóa quyền sửa Spawn của §e" + a[0] + "§f!"); return true;
        }
        if (n.equals("setbingo") && p.isOp()) {
            statueLoc = p.getLocation().getBlock().getLocation(); statueLoc.getBlock().setType(Material.JACK_O_LANTERN);
            getConfig().set("statue.world", statueLoc.getWorld().getName()); getConfig().set("statue.x", statueLoc.getBlockX()); getConfig().set("statue.y", statueLoc.getBlockY()); getConfig().set("statue.z", statueLoc.getBlockZ());
            saveConfig(); p.sendMessage("§6§l[CHILL MC] §aĐã đặt tượng quay thưởng Bí Ngô!"); return true;
        }
        if (n.equals("givekeybingo") && p.isOp()) { p.getInventory().addItem(getKeyItem(true)); p.sendMessage("§aĐã nhận Đầu Bí Ngô Quay Thưởng!"); return true; }
        if (n.equals("givepumpkinkey") && p.isOp()) { p.getInventory().addItem(getKeyItem(false)); p.sendMessage("§aReceived Lucky Pumpkin Head!"); return true; }
        if (n.equals("back")) {
            UUID id = p.getUniqueId(); LocalDate td = LocalDate.now();
            if (!td.equals(backDay.get(id))) { backDay.put(id, td); backUse.put(id, 0); }
            int u = backUse.getOrDefault(id, 0); if (u >= 5) { p.sendMessage("§cHết 5/5 lượt /back hôm nay!"); return true; }
            Location t = lastLoc.get(id); if (t == null) { p.sendMessage("§cKhông tìm thấy vị trí cũ!"); return true; }
            backUse.put(id, u + 1); p.teleport(t); p.sendMessage("§aĐã quay lại! Còn §e" + (4 - u) + "/5 §alượt."); return true;
        }
        if (n.equals("quaivat")) {
            if (!vi) { p.sendMessage("§cYou selected English! Use: §e/boss pumpkin"); return true; }
            if (a.length == 1 && a[0].equalsIgnoreCase("bingo")) { p.teleport(new Location(bossWorld, 5000.5, 221.0, 4985.5)); p.sendMessage("§6§l[CHILL MC] §aĐã vào khu §6Boss Bí Ngô§a!"); return true; }
            p.sendMessage("§cDùng: §e/quaivat bingo"); return true;
        }
        if (n.equals("boss")) {
            if (vi) { p.sendMessage("§cBạn đang chọn Tiếng Việt! Dùng: §e/quaivat bingo"); return true; }
            if (a.length == 1 && a[0].equalsIgnoreCase("pumpkin")) { p.teleport(new Location(bossWorld, 5000.5, 221.0, 4985.5)); p.sendMessage("§6§l[CHILL MC] §aTeleported to §6Pumpkin Boss§a!"); return true; }
            p.sendMessage("§cUse: §e/boss pumpkin"); return true;
        }
        return true;
    }
}
