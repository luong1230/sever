package me.chillmc.boss;
import org.bukkit.*; import org.bukkit.attribute.*; import org.bukkit.boss.*; import org.bukkit.command.*;
import org.bukkit.enchantments.Enchantment; import org.bukkit.entity.*; import org.bukkit.event.*;
import org.bukkit.event.block.*; import org.bukkit.event.entity.*; import org.bukkit.event.player.*;
import org.bukkit.event.inventory.*; import org.bukkit.inventory.*; import org.bukkit.inventory.meta.*;
import java.util.UUID;
import org.bukkit.plugin.java.JavaPlugin; import org.bukkit.potion.*; import java.util.*;

public class ChillBoss extends JavaPlugin implements Listener {
    Set<UUID> en = new HashSet<>(); Set<String> ed = new HashSet<>(Arrays.asList("luong"));
    Map<UUID, Long> bCd = new HashMap<>(), rCd = new HashMap<>(), pCd = new HashMap<>(); Map<UUID, Double> dmgMap = new HashMap<>();
    BossBar bar; LivingEntity mainBoss; int cd = 1000;
    boolean vi(Player p) { return p == null || !en.contains(p.getUniqueId()); }

    @Override public void onEnable() {
        saveDefaultConfig();
        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getScheduler().runTaskLater(this, () -> initSystem(), 60L);
    }

    World getArena() {
        World w = Bukkit.getWorld("world_boss");
        if (w == null) {
            WorldCreator wc = new WorldCreator("world_boss");
            wc.generator(new org.bukkit.generator.ChunkGenerator() { public ChunkData generateChunkData(World w, Random r, int x, int z, BiomeGrid b) { return createChunkData(w); } });
            wc.generateStructures(false); w = wc.createWorld();
            if (w != null) {
                w.setGameRule(GameRule.DO_MOB_SPAWNING, false); w.setGameRule(GameRule.MOB_GRIEFING, false); w.setTime(18000L);
                for (int x = -35; x <= 35; x++) for (int z = -35; z <= 35; z++) {
                    w.getBlockAt(x, 3, z).setType((Math.abs(x)%10==0 && Math.abs(z)%10==0) ? Material.AMETHYST_BLOCK : Material.OBSIDIAN, false);
                    if (Math.abs(x) == 35 || Math.abs(z) == 35) for (int y = 4; y <= 8; y++) w.getBlockAt(x, y, z).setType(Material.BARRIER, false);
                }
            }
        }
        return w;
    }

    void spawnMainBoss() {
        World w = getArena(); if (w == null) return;
        for (Entity e : w.getEntities()) if (!(e instanceof Player)) e.remove();
        dmgMap.clear();
        WitherSkeleton b = (WitherSkeleton) w.spawnEntity(new Location(w, 0.5, 4.0, 0.5), EntityType.WITHER_SKELETON);
        b.setCustomName("§d§l[BOSS] BÍ ẨN"); b.setCustomNameVisible(true);
        b.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(1000.0); b.setHealth(1000.0);
        b.getEquipment().setHelmet(new ItemStack(Material.AMETHYST_CLUSTER));
        b.getEquipment().setChestplate(new ItemStack(Material.NETHERITE_CHESTPLATE));
        b.getEquipment().setItemInMainHand(new ItemStack(Material.NETHERITE_HOE));
        mainBoss = b;
        for (Player p : Bukkit.getOnlinePlayers())
            p.sendMessage(vi(p) ? "§d§l[BOSS] BÍ ẨN (1000 HP) §fđã xuất hiện! Gõ §e/quai §fđể săn Key!" : "§d§l[MYSTERY BOSS] (1000 HP) §fspawned! Type §e/boss §fto fight!");
    }

    void initSystem() {
        getArena();
        bar = Bukkit.createBossBar("§d§l[BOSS] BÍ ẨN", BarColor.PURPLE, BarStyle.SOLID);
        spawnMainBoss();
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            World w = Bukkit.getWorld("world_boss"); if (w == null) return;
            if (--cd <= 0) { cd = 1000; spawnMainBoss(); }
            if (mainBoss != null && !mainBoss.isDead() && mainBoss.isValid()) {
                bar.setTitle("§d§l[BOSS] BÍ ẨN §f- §c" + (int) mainBoss.getHealth() + "/1000 HP");
                bar.setProgress(Math.max(0.0, Math.min(1.0, mainBoss.getHealth() / 1000.0)));
            } else {
                bar.setTitle("§d§l[BOSS] BÍ ẨN §7| §eXuất hiện sau: §f" + cd + "s");
                bar.setProgress(Math.max(0.0, Math.min(1.0, cd / 1000.0)));
            }
            for (Player p : Bukkit.getOnlinePlayers()) {
                boolean hasAdmin = false;
                for (ItemStack ar : p.getInventory().getArmorContents()) {
                    if (isAdminGear(ar)) { hasAdmin = true; break; }
                }
                if (hasAdmin && !p.isDead()) {
                    double mx = p.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue();
                    if (p.getHealth() < mx) p.setHealth(Math.min(mx, p.getHealth() + 20.0));
                }
                if (p.getWorld().getName().equals("world_boss")) { if (!bar.getPlayers().contains(p)) bar.addPlayer(p); }
                else if (bar.getPlayers().contains(p)) bar.removePlayer(p);
            }
        }, 20L, 20L);
    }
    ItemStack mkMysteryKey(int amt, boolean v) {
        ItemStack k = new ItemStack(Material.NETHER_STAR, amt); ItemMeta m = k.getItemMeta();
        m.setDisplayName(v ? "§d§l✦ CHÌA KHÓA BÍ ẨN ✦" : "§d§l✦ MYSTERY BOSS KEY ✦");
        m.setLore(Arrays.asList(v ? "§7Chuột phải vào Rương Bí Ẩn ở Spawn" : "§7Right-click Mystery Chest at Spawn", "§c• Key Rồng §7| §bKey Băng §7| §5Key Thần Chết §7| §6Key Bí Ngô"));
        m.addEnchant(Enchantment.MENDING, 1, true); m.setUnbreakable(true); k.setItemMeta(m); return k;
    }

    ItemStack mkBossKey(String t, int a, boolean v) {
        Material mat = t.equals("bang") ? Material.SNOWBALL : (t.equals("rong") ? Material.FIRE_CHARGE : (t.equals("thanchet") ? Material.BONE : Material.TRIPWIRE_HOOK));
        ItemStack k = new ItemStack(mat, a); ItemMeta m = k.getItemMeta();
        if (t.equals("bang")) m.setDisplayName(v ? "§b§lTINH THỂ BĂNG VĨNH CỬU (KEY BĂNG)" : "§b§lFROST CRYSTAL (FROST KEY)");
        else if (t.equals("rong")) m.setDisplayName(v ? "§c§lTRÁI TIM HỎA LONG (KEY RỒNG)" : "§c§lDRAGON HEART (DRAGON KEY)");
        else if (t.equals("thanchet")) m.setDisplayName(v ? "§5§lXƯƠNG CỐT TỬ THẦN (KEY THẦN CHẾT)" : "§5§lSOUL BONE (REAPER KEY)");
        else m.setDisplayName(v ? "§6§lHỒN CHÌA BÍ NGÔ (KEY BÍ NGÔ)" : "§6§lSOUL KEY (PUMPKIN KEY)");
        m.setLore(Arrays.asList(v ? "§cKhông thể đặt, dùng hay chế tạo" : "§cCannot place, use or craft", v ? "§aCầm trên tay và gõ /quayruong " + t : "§aHold and type /randomchest"));
        m.addEnchant(Enchantment.MENDING, 1, true); m.setUnbreakable(true); k.setItemMeta(m); return k;
    }

    String kType(ItemStack i) {
        if (i == null || !i.hasItemMeta() || !i.getItemMeta().hasDisplayName()) return "";
        String n = ChatColor.stripColor(i.getItemMeta().getDisplayName()).toUpperCase();
        if (i.getType() == Material.NETHER_STAR && (n.contains("BÍ ẨN") || n.contains("MYSTERY"))) return "mystery";
        if (i.getType() == Material.SNOWBALL && (n.contains("BĂNG") || n.contains("FROST"))) return "bang";
        if (i.getType() == Material.FIRE_CHARGE && (n.contains("HỎA LONG") || n.contains("DRAGON"))) return "rong";
        if (i.getType() == Material.BONE && (n.contains("TỬ THẦN") || n.contains("REAPER"))) return "thanchet";
        if (i.getType() == Material.TRIPWIRE_HOOK && (n.contains("BÍ NGÔ") || n.contains("PUMPKIN"))) return "bingo";
        return "";
    }

    ItemStack mkWeapon(String k, boolean v) {
        Material m = Material.GOLDEN_SWORD;
        if (k.contains("riu") || k.contains("bang") || k.contains("frost")) m = Material.DIAMOND_AXE;
        else if (k.contains("cung") || k.contains("rong") || k.contains("dragon")) m = Material.BOW;
        else if (k.contains("luoi") || k.contains("thanchet") || k.contains("reaper")) m = Material.NETHERITE_HOE;
        ItemStack it = new ItemStack(m); ItemMeta mt = it.getItemMeta();
        if (m == Material.DIAMOND_AXE) { mt.setDisplayName(v ? "§b§lRÌU BĂNG GIÁ" : "§b§lFROST KING AXE"); mt.setLore(Arrays.asList("§bĐóng Băng: 2% làm chậm 2s")); mt.addEnchant(Enchantment.DAMAGE_ALL, 4, true); }
        else if (m == Material.BOW) { mt.setDisplayName(v ? "§c§lCUNG HỎA LONG" : "§c§lFIRE DRAGON BOW"); mt.setLore(Arrays.asList("§cHỏa Cầu: 1.5% nổ x1.5 dame")); mt.addEnchant(Enchantment.ARROW_DAMAGE, 4, true); mt.addEnchant(Enchantment.ARROW_FIRE, 1, true); mt.addEnchant(Enchantment.ARROW_INFINITE, 1, true); }
        else if (m == Material.NETHERITE_HOE) { mt.setDisplayName(v ? "§5§lLƯỠI HÁI THẦN CHẾT" : "§5§lREAPER SCYTHE"); mt.setLore(Arrays.asList("§cSát thương chuẩn: §e20 HP (10 Tim)", "§dHút máu: §a+2.5 HP / đòn đánh")); mt.addEnchant(Enchantment.DAMAGE_ALL, 4, true); mt.addEnchant(Enchantment.FIRE_ASPECT, 1, true); }
        else { mt.setDisplayName(v ? "§6§lKIẾM BÍ NGÔ HUYỀN THOẠI" : "§6§lLEGENDARY PUMPKIN SWORD"); mt.setLore(Arrays.asList("§cBùng Cháy: 1% x1.8 dame")); mt.addEnchant(Enchantment.DAMAGE_ALL, 5, true); mt.addEnchant(Enchantment.FIRE_ASPECT, 2, true); mt.addEnchant(Enchantment.KNOCKBACK, 2, true); }
        mt.addEnchant(Enchantment.DURABILITY, 3, true); mt.addEnchant(Enchantment.MENDING, 1, true); it.setItemMeta(mt); return it;
    }

    ItemStack mkBook(int lv, boolean v) {
        ItemStack it = new ItemStack(Material.ENCHANTED_BOOK); ItemMeta m = it.getItemMeta();
        m.setDisplayName(lv == 1 ? (v ? "§6§lSÁCH BÍ NGÔ I" : "§6§lPUMPKIN BOOK I") : (v ? "§e§lSÁCH BÍ NGÔ II" : "§e§lPUMPKIN BOOK II"));
        m.setLore(Arrays.asList(lv == 1 ? "§aNhảy II, Chạy II, +5 Tim (20s/50s)" : "§aNhảy I, Chạy I, +2.5 Tim (20s/50s)"));
        m.addEnchant(Enchantment.DURABILITY, lv == 1 ? 3 : 1, true); m.addEnchant(Enchantment.MENDING, 1, true); it.setItemMeta(m); return it;
    }

    ItemStack rollCrateItem(String kt, boolean v) {
        double r = Math.random() * 100.0;
        if (r < 2.0) return mkWeapon(kt, v);
        if (r < 6.0) return mkBook(1, v);
        if (r < 14.0) return mkBook(2, v);
        if (r < 32.0) return new ItemStack(Material.DIAMOND, 4);
        if (r < 50.0) return new ItemStack(Material.GOLDEN_APPLE, 2);
        if (r < 65.0) return new ItemStack(Material.EXPERIENCE_BOTTLE, 16);
        return new ItemStack(Math.random() < 0.5 ? Material.ROTTEN_FLESH : Material.POISONOUS_POTATO, 6);
    }

    boolean isSpawnChest(org.bukkit.block.Block b) {
        if (b == null || !getConfig().contains("chest.world")) return false;
        return b.getWorld().getName().equals(getConfig().getString("chest.world")) && b.getX() == getConfig().getInt("chest.x") && b.getY() == getConfig().getInt("chest.y") && b.getZ() == getConfig().getInt("chest.z");
    }

        ItemStack mkAdminPiece(Material mat, String name, Color col, double hp, double atk, double arm, int prot, int thorns) {
        ItemStack it = new ItemStack(mat);
        LeatherArmorMeta mt = (LeatherArmorMeta) it.getItemMeta();
        mt.setDisplayName(name);
        mt.setColor(col);
        mt.setLore(Arrays.asList("§fTrang bị độc quyền §c§lADMIN HACKER", "§c+ " + (int) hp + " Máu tối đa §7| §e+ " + (int) atk + " Sức mạnh", "§6Kháng Lửa 100% §7(Không chắn tầm nhìn)"));
        EquipmentSlot slot = mat == Material.LEATHER_HELMET ? EquipmentSlot.HEAD : (mat == Material.LEATHER_CHESTPLATE ? EquipmentSlot.CHEST : (mat == Material.LEATHER_LEGGINGS ? EquipmentSlot.LEGS : EquipmentSlot.FEET));
        mt.addAttributeModifier(Attribute.GENERIC_MAX_HEALTH, new AttributeModifier(UUID.randomUUID(), "adm_hp", hp, AttributeModifier.Operation.ADD_NUMBER, slot));
        mt.addAttributeModifier(Attribute.GENERIC_ATTACK_DAMAGE, new AttributeModifier(UUID.randomUUID(), "adm_atk", atk, AttributeModifier.Operation.ADD_NUMBER, slot));
        mt.addAttributeModifier(Attribute.GENERIC_ARMOR, new AttributeModifier(UUID.randomUUID(), "adm_arm", arm, AttributeModifier.Operation.ADD_NUMBER, slot));
        mt.addEnchant(Enchantment.PROTECTION_ENVIRONMENTAL, prot, true);
        if (thorns > 0) mt.addEnchant(Enchantment.THORNS, thorns, true);
        mt.setUnbreakable(true);
        mt.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        it.setItemMeta(mt);
        return it;
    }

    ItemStack mkAdminBow() {
        ItemStack bw = new ItemStack(Material.BOW);
        ItemMeta mt = bw.getItemMeta();
        mt.setDisplayName("§c§l[ADMIN] §e§lTHẦN CUNG THIÊN LÔI HỎA NGỤC");
        mt.setLore(Arrays.asList(
            "§fThần binh tối thượng của §c§lADMIN HACKER",
            "§e✦ Phù phép: §cSức Mạnh 1000 §7| §6Lửa 100 §7| §bBật Lùi 50 §7| §aVô Hạn",
            "§e✦ Tuyệt kỹ: §eGiáng 3 Tia Sét §7+ §cThiêu Đốt Lửa Địa Ngục",
            "§f✦ Độ bền: §aKhông Thể Phá Hủy (Vĩnh Viễn)"
        ));
        mt.addEnchant(Enchantment.ARROW_DAMAGE, 1000, true);
        mt.addEnchant(Enchantment.ARROW_FIRE, 100, true);
        mt.addEnchant(Enchantment.ARROW_KNOCKBACK, 50, true);
        mt.addEnchant(Enchantment.ARROW_INFINITE, 1, true);
        mt.addEnchant(Enchantment.DURABILITY, 100, true);
        mt.addEnchant(Enchantment.MENDING, 1, true);
        mt.setUnbreakable(true);
        bw.setItemMeta(mt);
        return bw;
    }

    boolean isAdminBow(ItemStack it) {
        return it != null && it.getType() == Material.BOW && it.hasItemMeta() && it.getItemMeta().hasDisplayName()
            && ChatColor.stripColor(it.getItemMeta().getDisplayName()).contains("THẦN CUNG THIÊN LÔI");
    }

    void syncAdminArrow(Player p, ItemStack held) {
        if (isAdminBow(held)) {
            if (!p.getInventory().contains(Material.ARROW)) {
                ItemStack dm = new ItemStack(Material.ARROW, 1);
                ItemMeta dmt = dm.getItemMeta();
                dmt.setDisplayName("§8[ADMIN] Mũi Tên Vô Tận");
                dm.setItemMeta(dmt);
                if (p.getInventory().getItem(9) == null) p.getInventory().setItem(9, dm);
                else p.getInventory().addItem(dm);
                p.updateInventory();
            }
        } else {
            ItemStack[] inv = p.getInventory().getContents();
            for (int i = 0; i != inv.length; i++) {
                ItemStack x = inv[i];
                if (x != null && x.getType() == Material.ARROW && x.hasItemMeta() && x.getItemMeta().hasDisplayName() && x.getItemMeta().getDisplayName().contains("Mũi Tên Vô Tận")) {
                    p.getInventory().setItem(i, null);
                }
            }
            p.updateInventory();
        }
    }

    @EventHandler public void onAdminSwapSlot(PlayerItemHeldEvent e) {
        Player p = e.getPlayer();
        syncAdminArrow(p, p.getInventory().getItem(e.getNewSlot()));
    }

    @EventHandler public void onAdminDropArrow(PlayerDropItemEvent e) {
        ItemStack x = e.getItemDrop().getItemStack();
        if (x.getType() == Material.ARROW && x.hasItemMeta() && x.getItemMeta().hasDisplayName() && x.getItemMeta().getDisplayName().contains("Mũi Tên Vô Tận")) {
            e.getItemDrop().remove();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST) public void onAdminBowHit(org.bukkit.event.entity.ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof Arrow)) return;
        Arrow ar = (Arrow) e.getEntity();
        if (!(ar.getShooter() instanceof Player)) return;
        Player p = (Player) ar.getShooter();
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand != null && hand.hasItemMeta() && hand.getItemMeta().hasDisplayName()
            && ChatColor.stripColor(hand.getItemMeta().getDisplayName()).contains("THẦN CUNG THIÊN LÔI")) {
            Location loc = ar.getLocation();
            World w = loc.getWorld();
            for (int i = 0; i < 3; i++) w.strikeLightning(loc);
            w.spawnParticle(Particle.FLAME, loc, 60, 2.0, 1.0, 2.0, 0.1);
            for (Entity ent : w.getNearbyEntities(loc, 4.0, 4.0, 4.0)) {
                if (ent instanceof LivingEntity && !ent.equals(p)) {
                    ent.setFireTicks(400);
                    ((LivingEntity) ent).damage(99999.0, p);
                }
            }
            ar.remove();
        }
    }

    ItemStack mkAdminSword(boolean weak) {
        ItemStack sw = new ItemStack(Material.WOODEN_SWORD);
        ItemMeta mt = sw.getItemMeta();
        if (!weak) {
            mt.setDisplayName("§6§l[ADMIN] §c§lKIẾM GỖ MẠNH NHẤT LỊCH SỬ");
            mt.setLore(Arrays.asList(
                "§fTuyệt tác tối thượng của §c§lADMIN HACKER",
                "§e✦ Phù phép: §cSắc Bén 1000 §7| §cHại Thây Ma 1000 §7| §cHại Chân Đốt 1000",
                "§e✦ Uy lực: §6Lửa 100 §7| §bBật Lùi 50 §7| §aNhặt 100 §7| §dQuét Cạnh 100",
                "§e✦ Thuộc tính: §c+1000 Sức Mạnh §7| §bChém Liên Thanh Không Độ Trễ",
                "§e✦ Tuyệt kỹ: §eGiáng Sét Thiên Lôi mỗi đòn đánh",
                "§f✦ Độ bền: §aKhông Thể Phá Hủy (Vĩnh Viễn)"
            ));
            mt.addEnchant(Enchantment.DAMAGE_ALL, 1000, true);
            mt.addEnchant(Enchantment.DAMAGE_UNDEAD, 1000, true);
            mt.addEnchant(Enchantment.DAMAGE_ARTHROPODS, 1000, true);
            mt.addEnchant(Enchantment.FIRE_ASPECT, 100, true);
            mt.addEnchant(Enchantment.KNOCKBACK, 50, true);
            mt.addEnchant(Enchantment.LOOT_BONUS_MOBS, 100, true);
            mt.addEnchant(Enchantment.SWEEPING_EDGE, 100, true);
            mt.addEnchant(Enchantment.DURABILITY, 100, true);
            mt.addAttributeModifier(Attribute.GENERIC_ATTACK_DAMAGE, new AttributeModifier(UUID.randomUUID(), "god_atk", 1000.0, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlot.HAND));
            mt.addAttributeModifier(Attribute.GENERIC_ATTACK_SPEED, new AttributeModifier(UUID.randomUUID(), "god_spd", 4.0, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlot.HAND));
        } else {
            mt.setDisplayName("§b§l[ADMIN] KIẾM GỖ GIAO LƯU HUYỀN THOẠI");
            mt.setLore(Arrays.asList(
                "§fVũ khí giao lưu của §c§lADMIN HACKER",
                "§e✦ Phù phép: §aSắc Bén VI §7| §6Lửa II §7| §bBật Lùi I §7| §dQuét Cạnh III",
                "§e✦ Tuyệt kỹ: §bTia Sét Biểu Diễn §7(Không gây sát thương sét)",
                "§f✦ Độ bền: §aKhông Thể Phá Hủy §7(Cân bằng PvP vui với người chơi)"
            ));
            mt.addEnchant(Enchantment.DAMAGE_ALL, 6, true);
            mt.addEnchant(Enchantment.FIRE_ASPECT, 2, true);
            mt.addEnchant(Enchantment.KNOCKBACK, 1, true);
            mt.addEnchant(Enchantment.SWEEPING_EDGE, 3, true);
            mt.addEnchant(Enchantment.DURABILITY, 10, true);
        }
        mt.addEnchant(Enchantment.MENDING, 1, true);
        mt.setUnbreakable(true);
        sw.setItemMeta(mt);
        return sw;
    }

    void giveFullAdminArmor(Player t) {
        Color whiteMask = Color.fromRGB(255, 255, 255);
        Color blackSuit = Color.fromRGB(12, 12, 15);
        t.getInventory().addItem(
            mkAdminPiece(Material.LEATHER_HELMET, "§f§l[ADMIN] MŨ MẶT NẠ HACKER", whiteMask, 50.0, 15.0, 5.0, 10, 100),
            mkAdminPiece(Material.LEATHER_CHESTPLATE, "§8§l[ADMIN] ÁO VEST HACKER", blackSuit, 50.0, 20.0, 8.0, 10, 100),
            mkAdminPiece(Material.LEATHER_LEGGINGS, "§8§l[ADMIN] QUẦN VEST HACKER", blackSuit, 50.0, 10.0, 6.0, 10, 100),
            mkAdminPiece(Material.LEATHER_BOOTS, "§8§l[ADMIN] GIÀY VEST HACKER", blackSuit, 50.0, 5.0, 4.0, 10, 100)
        );
    }

    void giveWeakAdminArmor(Player t) {
        Color whiteMask = Color.fromRGB(230, 230, 230);
        Color blackSuit = Color.fromRGB(35, 35, 42);
        t.getInventory().addItem(
            mkAdminPiece(Material.LEATHER_HELMET, "§f§l[ADMIN] MŨ HACKER (GIAO LƯU)", whiteMask, 10.0, 2.0, 3.0, 4, 2),
            mkAdminPiece(Material.LEATHER_CHESTPLATE, "§7§l[ADMIN] ÁO HACKER (GIAO LƯU)", blackSuit, 10.0, 3.0, 6.0, 4, 2),
            mkAdminPiece(Material.LEATHER_LEGGINGS, "§7§l[ADMIN] QUẦN HACKER (GIAO LƯU)", blackSuit, 10.0, 2.0, 5.0, 4, 2),
            mkAdminPiece(Material.LEATHER_BOOTS, "§7§l[ADMIN] GIÀY HACKER (GIAO LƯU)", blackSuit, 10.0, 1.0, 3.0, 4, 2)
        );
    }

    boolean isAdminGear(ItemStack it) {
        return it != null && it.hasItemMeta() && it.getItemMeta().hasDisplayName()
            && ChatColor.stripColor(it.getItemMeta().getDisplayName()).contains("[ADMIN]");
    }

    @EventHandler(priority = EventPriority.HIGHEST) public void onAdminNoHunger(FoodLevelChangeEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        Player p = (Player) e.getEntity();
        for (ItemStack ar : p.getInventory().getArmorContents()) {
            if (isAdminGear(ar)) {
                e.setCancelled(true);
                p.setFoodLevel(20);
                p.setSaturation(20.0f);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST) public void onAdminCombust(EntityCombustEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        Player p = (Player) e.getEntity();
        for (ItemStack ar : p.getInventory().getArmorContents()) {
            if (isAdminGear(ar)) {
                e.setCancelled(true);
                p.setFireTicks(-20);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST) public void onAdminFireImmune(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        EntityDamageEvent.DamageCause c = e.getCause();
        if (c == EntityDamageEvent.DamageCause.FIRE || c == EntityDamageEvent.DamageCause.FIRE_TICK || c == EntityDamageEvent.DamageCause.LAVA || c == EntityDamageEvent.DamageCause.HOT_FLOOR || c == EntityDamageEvent.DamageCause.LIGHTNING) {
            Player p = (Player) e.getEntity();
            for (ItemStack ar : p.getInventory().getArmorContents()) {
                if (isAdminGear(ar)) {
                    e.setCancelled(true);
                    p.setFireTicks(-20);
                    return;
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST) public void onDmgBoss(EntityDamageByEntityEvent e) {
        Player p = (e.getDamager() instanceof Player) ? (Player) e.getDamager() : ((e.getDamager() instanceof Arrow && ((Arrow) e.getDamager()).getShooter() instanceof Player) ? (Player) ((Arrow) e.getDamager()).getShooter() : null);
        if (p != null) {
            ItemStack h = p.getInventory().getItemInMainHand();
            if (h != null && h.hasItemMeta() && h.getItemMeta().hasDisplayName()) {
                String n = ChatColor.stripColor(h.getItemMeta().getDisplayName()).toUpperCase();
                if (n.contains("KIẾM GỖ MẠNH NHẤT LỊCH SỬ")) { e.getEntity().getWorld().strikeLightningEffect(e.getEntity().getLocation()); e.setDamage(99999.0); }
                else if (n.contains("KIẾM GỖ GIAO LƯU")) { e.getEntity().getWorld().strikeLightningEffect(e.getEntity().getLocation()); }
                else if (n.contains("LƯỠI HÁI") || n.contains("REAPER SCYTHE")) { e.setDamage(20.0); p.setHealth(Math.min(p.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue(), p.getHealth() + 2.5)); }
                else if ((n.contains("KIẾM BÍ NGÔ") || n.contains("PUMPKIN SWORD")) && Math.random() < 0.01) e.setDamage(e.getDamage() * 1.8);
                else if ((n.contains("RÌU BĂNG") || n.contains("FROST")) && Math.random() < 0.02 && e.getEntity() instanceof LivingEntity) ((LivingEntity) e.getEntity()).addPotionEffect(new PotionEffect(PotionEffectType.SLOW, 40, 2));
            }
            if (mainBoss != null && e.getEntity().getUniqueId().equals(mainBoss.getUniqueId())) dmgMap.put(p.getUniqueId(), dmgMap.getOrDefault(p.getUniqueId(), 0.0) + e.getFinalDamage());
        }
    }

    @EventHandler public void onBossKill(EntityDeathEvent e) {
        if (mainBoss == null || !e.getEntity().getUniqueId().equals(mainBoss.getUniqueId())) return;
        e.getDrops().clear(); e.setDroppedExp(1000);
        List<Map.Entry<UUID, Double>> top = new ArrayList<>(dmgMap.entrySet());
        top.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        Bukkit.broadcastMessage("§d§l====== [ TOP SÁT THƯƠNG BOSS BÍ ẨN ] ======");
        for (int i = 0; i < Math.min(10, top.size()); i++) {
            UUID id = top.get(i).getKey(); int keys = 10 - i; Player pl = Bukkit.getPlayer(id);
            String name = pl != null ? pl.getName() : Bukkit.getOfflinePlayer(id).getName();
            Bukkit.broadcastMessage("§e#" + (i + 1) + " §f" + name + " §7- §c" + top.get(i).getValue().intValue() + " dame §a(+" + keys + " Chìa Khóa Bí Ẩn)");
            if (pl != null && pl.isOnline()) for (ItemStack left : pl.getInventory().addItem(mkMysteryKey(keys, vi(pl))).values()) pl.getWorld().dropItemNaturally(pl.getLocation(), left);
        }
        Bukkit.broadcastMessage("§d§l=========================================="); dmgMap.clear();
    }
    @EventHandler(priority = EventPriority.HIGHEST) public void onBrk(BlockBreakEvent e) { if (isSpawnChest(e.getBlock()) && !ed.contains(e.getPlayer().getName().toLowerCase())) { e.setCancelled(true); return; } String w = e.getBlock().getWorld().getName(); if ((w.equals("world_boss") || e.getBlock().getLocation().distance(e.getBlock().getWorld().getSpawnLocation()) < 300) && !ed.contains(e.getPlayer().getName().toLowerCase())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST) public void onPlc(BlockPlaceEvent e) {
        if (!kType(e.getItemInHand()).isEmpty()) { e.setCancelled(true); return; }
        String w = e.getBlock().getWorld().getName();
        if (w.equals("world_boss") && e.getPlayer().getGameMode() != GameMode.CREATIVE) { e.setCancelled(true); return; }
        if (e.getBlock().getLocation().distance(e.getBlock().getWorld().getSpawnLocation()) < 300 && !ed.contains(e.getPlayer().getName().toLowerCase())) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGHEST) public void onBossArenaPvP(EntityDamageByEntityEvent e) {
        if (e.getEntity() instanceof Player && e.getEntity().getWorld().getName().equals("world_boss")) {
            Player att = (e.getDamager() instanceof Player) ? (Player) e.getDamager() : ((e.getDamager() instanceof Arrow && ((Arrow) e.getDamager()).getShooter() instanceof Player) ? (Player) ((Arrow) e.getDamager()).getShooter() : null);
            if (att != null) e.setCancelled(true);
        }
    }
    @EventHandler(priority = EventPriority.HIGHEST) public void onCrK(PrepareItemCraftEvent e) { for (ItemStack i : e.getInventory().getMatrix()) if (!kType(i).isEmpty()) { e.getInventory().setResult(null); return; } }
    @EventHandler(priority = EventPriority.HIGHEST) public void onThK(ProjectileLaunchEvent e) { if (e.getEntity() instanceof Snowball && e.getEntity().getShooter() instanceof Player && !kType(((Player) e.getEntity().getShooter()).getInventory().getItemInMainHand()).isEmpty()) e.setCancelled(true); }
        void usePumpkinSkill(Player p) {
        long now = System.currentTimeMillis(), rem = (pCd.getOrDefault(p.getUniqueId(), 0L) + 30000L - now) / 1000L;
        if (rem > 0) { p.sendMessage(vi(p) ? "§c§l[BÍ NGÔ] §fChờ §e" + rem + "s§f!" : "§c§l[PUMPKIN] §fWait §e" + rem + "s§f!"); return; }
        pCd.put(p.getUniqueId(), now);
        p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP, 300, 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.INCREASE_DAMAGE, 300, 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 300, 1));
        p.sendMessage(vi(p) ? "§6§l[BÍ NGÔ] §aKích hoạt Nhảy II, Sức Mạnh II, Tốc Độ II (15s)!" : "§6§l[PUMPKIN] §aSkill active 15s!");
    }
    @EventHandler public void onSwapPumpkin(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer(); ItemStack hm = p.getInventory().getHelmet(), mn = p.getInventory().getItemInMainHand();
        if ((hm != null && hm.getType().name().contains("PUMPKIN")) || (mn != null && mn.getType().name().contains("PUMPKIN"))) { e.setCancelled(true); usePumpkinSkill(p); }
    }
        ItemStack guiBtn(Material m, String name, String lore) {
        ItemStack it = new ItemStack(m); ItemMeta mt = it.getItemMeta();
        mt.setDisplayName(name); mt.setLore(Arrays.asList(lore)); it.setItemMeta(mt); return it;
    }

    void openQuickMenu(Player p) {
        boolean v = vi(p);
        Inventory inv = Bukkit.createInventory(null, 27, v ? "§6§l* CHỌN SỐ LƯỢNG QUAY NHANH *" : "§6§l* SELECT QUICK SPIN AMOUNT *");
        for (int i = 0; i < 27; i++) inv.setItem(i, new ItemStack(Material.BLACK_STAINED_GLASS_PANE));
        inv.setItem(10, guiBtn(Material.EMERALD, v ? "§a§lQUAY NHANH x1 KEY" : "§a§lQUICK SPIN x1 KEY", v ? "§7Trừ 1 Key và nhận ngay quà" : "§7Use 1 Key for instant reward"));
        inv.setItem(12, guiBtn(Material.EMERALD_BLOCK, v ? "§a§lQUAY NHANH x5 KEYS" : "§a§lQUICK SPIN x5 KEYS", v ? "§7Trừ 5 Keys và nhận ngay 5 quà" : "§7Use 5 Keys for 5 rewards"));
        inv.setItem(14, guiBtn(Material.DIAMOND_BLOCK, v ? "§b§lQUAY NHANH x10 KEYS" : "§b§lQUICK SPIN x10 KEYS", v ? "§7Trừ 10 Keys và nhận ngay 10 quà" : "§7Use 10 Keys for 10 rewards"));
        inv.setItem(16, guiBtn(Material.NETHER_STAR, v ? "§d§lQUAY NHANH TẤT CẢ KEYS" : "§d§lQUICK SPIN ALL KEYS", v ? "§7Quay toàn bộ Key cùng loại trong túi" : "§7Spin all matching Keys in inventory"));
        p.openInventory(inv);
    }

    int takeKeys(Player p, String type, int want) {
        int took = 0;
        for (int i = 0; i < p.getInventory().getSize() && took < want; i++) {
            ItemStack it = p.getInventory().getItem(i);
            if (kType(it).equals(type)) {
                int tk = Math.min(it.getAmount(), want - took);
                it.setAmount(it.getAmount() - tk);
                took += tk;
            }
        }
        return took;
    }

    void runBulkSpin(Player p, String kt, int want) {
        boolean v = vi(p);
        int used = takeKeys(p, kt, want);
        if (used <= 0) { p.sendMessage(v ? "§cKhông đủ Key trong túi!" : "§cNot enough Keys!"); return; }
        int wp = 0, b1 = 0, b2 = 0, dia = 0, gap = 0, xp = 0, trash = 0;
        for (int i = 0; i < used; i++) {
            ItemStack rw = rollCrateItem(kt, v);
            String dn = (rw.hasItemMeta() && rw.getItemMeta().hasDisplayName()) ? ChatColor.stripColor(rw.getItemMeta().getDisplayName()) : "";
            if (dn.contains("KIẾM") || dn.contains("RÌU") || dn.contains("CUNG") || dn.contains("LƯỠI HÁI") || dn.contains("SWORD") || dn.contains("AXE") || dn.contains("BOW") || dn.contains("SCYTHE")) wp++;
            else if (dn.contains("I") && !dn.contains("II")) b1++;
            else if (dn.contains("II")) b2++;
            else if (rw.getType() == Material.DIAMOND) dia += rw.getAmount();
            else if (rw.getType() == Material.GOLDEN_APPLE) gap += rw.getAmount();
            else if (rw.getType() == Material.EXPERIENCE_BOTTLE) xp += rw.getAmount();
            else trash += rw.getAmount();
            for (ItemStack left : p.getInventory().addItem(rw).values()) p.getWorld().dropItemNaturally(p.getLocation(), left);
        }
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.3f);
        p.sendMessage(v ? "§6§l[QUAY NHANH x" + used + "] §aTrúng: §c" + wp + " Vũ Khí§7, §6" + b1 + " Sách I§7, §e" + b2 + " Sách II§7, §b" + dia + " KC§7, §6" + gap + " Táo Vàng§7, §a" + xp + " XP§7, §7" + trash + " Đồ Xui"
                        : "§6§l[QUICK SPIN x" + used + "] §aWon: §c" + wp + " Weapons§7, §6" + b1 + " Book I§7, §e" + b2 + " Book II§7, §b" + dia + " Dia§7, §6" + gap + " GApple§7, §a" + xp + " XP§7, §7" + trash + " Trash");
    }

    @EventHandler public void onMenuClick(InventoryClickEvent e) {
        String t = e.getView().getTitle();
        if (!t.contains("CHỌN SỐ LƯỢNG QUAY NHANH") && !t.contains("SELECT QUICK SPIN AMOUNT")) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player p = (Player) e.getWhoClicked();
        String kt = kType(p.getInventory().getItemInMainHand());
        if (kt.isEmpty() || kt.equals("mystery")) { p.closeInventory(); return; }
        int sl = e.getRawSlot();
        if (sl == 10) { p.closeInventory(); runBulkSpin(p, kt, 1); }
        else if (sl == 12) { p.closeInventory(); runBulkSpin(p, kt, 5); }
        else if (sl == 14) { p.closeInventory(); runBulkSpin(p, kt, 10); }
        else if (sl == 16) { p.closeInventory(); runBulkSpin(p, kt, 64); }
    }
    @EventHandler public void onInt(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer(); boolean v = vi(p);
        if (e.getClickedBlock() != null && isSpawnChest(e.getClickedBlock())) {
            e.setCancelled(true);
            if (e.getAction() == Action.LEFT_CLICK_BLOCK) { p.sendMessage(v ? "§d§l[RƯƠNG BÍ ẨN] §fTỉ lệ: §c25% Key Rồng §7| §b25% Key Băng §7| §525% Key Thần Chết §7| §625% Key Bí Ngô" : "§d§l[MYSTERY CHEST] §fRates: §c25% Dragon §7| §b25% Frost §7| §525% Reaper §7| §625% Pumpkin"); return; }
            if (e.getAction() == Action.RIGHT_CLICK_BLOCK) {
                ItemStack hand = p.getInventory().getItemInMainHand();
                if (!kType(hand).equals("mystery")) { p.sendMessage(v ? "§c§l[RƯƠNG BÍ ẨN] §fCầm §dChìa Khóa Bí Ẩn §fđể mở rương này!" : "§c§l[MYSTERY CHEST] §fHold a §dMystery Key §fto open!"); return; }
                hand.setAmount(hand.getAmount() - 1);
                String[] pool = {"rong", "bang", "thanchet", "bingo"};
                ItemStack wk = mkBossKey(pool[(int) (Math.random() * 4)], 1, v);
                for (ItemStack left : p.getInventory().addItem(wk).values()) p.getWorld().dropItemNaturally(p.getLocation(), left);
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.4f);
                p.sendMessage(v ? "§d§l[RƯƠNG BÍ ẨN] §aNhận được: " + wk.getItemMeta().getDisplayName() + " §7(Gõ §e/quayruong §7để mở đồ!)" : "§d§l[MYSTERY CHEST] §aGot: " + wk.getItemMeta().getDisplayName());
            }
            return;
        }
        if (e.getAction() == Action.LEFT_CLICK_AIR || e.getAction() == Action.LEFT_CLICK_BLOCK) {
            ItemStack h = p.getInventory().getItemInMainHand();
            String kt = kType(h);
            if (!kt.isEmpty() && !kt.equals("mystery")) {
                e.setCancelled(true);
                h.setAmount(h.getAmount() - 1);
                ItemStack rw = rollCrateItem(kt, v);
                for (ItemStack left : p.getInventory().addItem(rw).values()) p.getWorld().dropItemNaturally(p.getLocation(), left);
                String wn = rw.hasItemMeta() && rw.getItemMeta().hasDisplayName() ? rw.getItemMeta().getDisplayName() : (rw.getAmount() + "x " + rw.getType().name());
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.3f);
                p.sendMessage(v ? "§6§l[RƯƠNG BOSS] §aTrúng thưởng: " + wn : "§6§l[BOSS CRATE] §aWon: " + wn);
            }
            return;
        }
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack it = e.getItem(); if (it == null) return;
        String rkt = kType(it); if (!rkt.isEmpty() && !rkt.equals("mystery")) { e.setCancelled(true); openQuickMenu(p); return; }
        if (it.getType().name().contains("PUMPKIN")) { e.setCancelled(true); usePumpkinSkill(p); return; }
        if (it.hasItemMeta() && it.getItemMeta().hasDisplayName() && (ChatColor.stripColor(it.getItemMeta().getDisplayName()).contains("SÁCH BÍ NGÔ") || ChatColor.stripColor(it.getItemMeta().getDisplayName()).contains("PUMPKIN BOOK"))) {
            e.setCancelled(true); long now = System.currentTimeMillis(), rem = (bCd.getOrDefault(p.getUniqueId(), 0L) + 50000L - now) / 1000L;
            if (rem > 0) { p.sendMessage(v ? "§c§l[SÁCH] §fĐang hồi chiêu! Chờ §e" + rem + "s§f." : "§c§l[BOOK] §fCooldown! Wait §e" + rem + "s§f."); return; }
            bCd.put(p.getUniqueId(), now); boolean b2 = ChatColor.stripColor(it.getItemMeta().getDisplayName()).contains("II");
            p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP, 400, b2 ? 0 : 1));
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 400, b2 ? 0 : 1));
            p.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(b2 ? 25.0 : 30.0);
            p.sendMessage(v ? "§6§l[SÁCH BÍ NGÔ] §aKích hoạt 20s (Hồi chiêu 50s)!" : "§6§l[PUMPKIN BOOK] §aActive 20s (50s CD)!");
            Bukkit.getScheduler().runTaskLater(this, () -> { if (p.isOnline()) { p.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(20.0); if (p.getHealth() > 20.0) p.setHealth(20.0); } }, 400L);
        }
    }
    ItemStack mkYellowLeather(Material mat, boolean v) {
        ItemStack it = new ItemStack(mat);
        LeatherArmorMeta mt = (LeatherArmorMeta) it.getItemMeta();
        mt.setDisplayName(v ? "§e§lCHILL MC §7(Tân Thủ)" : "§e§lCHILL MC §7(Starter)");
        mt.setColor(Color.fromRGB(255, 215, 0));
        it.setItemMeta(mt);
        return it;
    }

    void giveTanThuKit(Player pl) {
        boolean v = vi(pl);
        String path = "claimed." + pl.getUniqueId();
        if (getConfig().getBoolean(path, false)) {
            pl.sendMessage(v ? "§c§l[GIFTCODE] §fBạn đã nhận gói quà Tân Thủ rồi!"
                             : "§c§l[GIFTCODE] §fYou have already claimed the Starter Kit!");
            return;
        }
        getConfig().set(path, true); saveConfig();
        ItemStack[] kit = {
            mkYellowLeather(Material.LEATHER_HELMET, v), mkYellowLeather(Material.LEATHER_CHESTPLATE, v),
            mkYellowLeather(Material.LEATHER_LEGGINGS, v), mkYellowLeather(Material.LEATHER_BOOTS, v),
            new ItemStack(Material.IRON_SWORD), new ItemStack(Material.IRON_PICKAXE),
            new ItemStack(Material.IRON_AXE), new ItemStack(Material.IRON_SHOVEL),
            new ItemStack(Material.COOKED_BEEF, 32)
        };
        for (ItemStack it : kit) for (ItemStack left : pl.getInventory().addItem(it).values()) pl.getWorld().dropItemNaturally(pl.getLocation(), left);
        pl.playSound(pl.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.3f);
        pl.sendMessage(v ? "§a§l[GIFTCODE] §fNhập mã thành công! Nhận bộ §eGiáp Da CHILL MC§f, §fCông Cụ Sắt §fvà §632 Bít Tết§f!"
                         : "§a§l[GIFTCODE] §fCode redeemed! Received §eCHILL MC Leather Armor§f, §fIron Tools §fand §632 Steak§f!");
    }

    @EventHandler(priority = EventPriority.LOWEST) public void onCodeTanThu(PlayerCommandPreprocessEvent e) {
        String msg = e.getMessage().trim().toLowerCase();
        if (msg.equals("/code tanthu") || msg.equals("/code starter") || msg.equals("/giftcode tanthu") || msg.equals("/giftcode starter")) {
            e.setCancelled(true);
            giveTanThuKit(e.getPlayer());
        }
    }

    @Override public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        String cmd = c.getName().toLowerCase(); List<String> ag = Arrays.asList(a);
        if ((cmd.equals("tiengviet") || cmd.equals("tv")) && s instanceof Player) { en.remove(((Player) s).getUniqueId()); s.sendMessage("§aĐã chuyển sang Tiếng Việt!"); return true; }
        if ((cmd.equals("tienganh") || cmd.equals("ta")) && s instanceof Player) { en.add(((Player) s).getUniqueId()); s.sendMessage("§aSwitched to English!"); return true; }
                if ((cmd.equals("baocao") || cmd.equals("report")) && s instanceof Player) {
            Player pl = (Player) s; boolean v = vi(pl);
            if (ag.size() < 2) {
                pl.sendMessage(v ? "§cCú pháp: §e/baocao <tên_người_chơi> <lý_do>" : "§cUsage: §e/report <player> <reason>");
                return true;
            }
            long now = System.currentTimeMillis(), rem = (rCd.getOrDefault(pl.getUniqueId(), 0L) + 30000L - now) / 1000L;
            if (rem > 0 && !pl.isOp()) {
                pl.sendMessage(v ? "§cVui lòng chờ §e" + rem + "s §cđể gửi báo cáo tiếp theo!" : "§cPlease wait §e" + rem + "s §cbefore reporting again!");
                return true;
            }
            rCd.put(pl.getUniqueId(), now);
            String target = ag.get(0);
            String reason = String.join(" ", ag.subList(1, ag.size()));
            List<String> list = getConfig().getStringList("reports");
            list.add("§e" + pl.getName() + " §7-> §c" + target + "§7: §f" + reason);
            getConfig().set("reports", list); saveConfig();
            pl.playSound(pl.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
            pl.sendMessage(v ? "§a§l[BÁO CÁO] §fĐã gửi tố cáo §c" + target + " §fvới lý do: §e" + reason : "§a§l[REPORT] §fReported §c" + target + " §ffor: §e" + reason);
            for (Player op : Bukkit.getOnlinePlayers()) {
                if (op.isOp()) {
                    op.playSound(op.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.5f, 1.5f);
                    op.sendMessage(vi(op) ? "§c§l[TỐ CÁO MỚI] §e" + pl.getName() + " §fbáo cáo §c" + target + "§f: §e" + reason
                                          : "§c§l[NEW REPORT] §e" + pl.getName() + " §freported §c" + target + "§f: §e" + reason);
                }
            }
            return true;
        }
        if (cmd.equals("xembaocao") || cmd.equals("viewreports")) {
            if (s instanceof Player && !((Player) s).isOp()) return true;
            List<String> list = getConfig().getStringList("reports");
            s.sendMessage("§6§l=== DANH SÁCH BÁO CÁO (" + list.size() + ") ===");
            if (list.isEmpty()) s.sendMessage("§7Chưa có báo cáo nào.");
            else for (int i = 0; i < list.size(); i++) s.sendMessage("§f#" + (i + 1) + " " + list.get(i));
            return true;
        }
        if (cmd.equals("xoabaocao") || cmd.equals("clearreports")) {
            if (s instanceof Player && !((Player) s).isOp()) return true;
            getConfig().set("reports", new ArrayList<String>()); saveConfig();
            s.sendMessage("§a§l[CHILL MC] §fĐã xóa sạch toàn bộ lịch sử báo cáo!");
            return true;
        }
        if (cmd.equals("helpchillmc") && s instanceof Player) {
            s.sendMessage(vi((Player) s)
                ? "§6§l=== HƯỚNG DẪN CHILL MC ===\n§e/tv | /tiengviet §f- Chuyển sang Tiếng Việt\n§e/ta | /tienganh §f- Switch to English\n§e/quai §f- Vào săn Boss Bí Ẩn (1000 HP - 1000s)\n§eChuột Trái Key Boss §f- Quay nhanh 1 lần\n§eChuột Phải Key Boss §f- Mở bảng Quay Nhanh (x1/x5/x10/All)\n§e/xemruongquai §f- Xem tỉ lệ rương Boss"
                : "§6§l=== CHILL MC GUIDE ===\n§e/tv | /tiengviet §f- Switch to Vietnamese\n§e/ta | /tienganh §f- Switch to English\n§e/boss §f- Fight Mystery Boss (1000 HP - 1000s)\n§eLeft-Click Boss Key §f- Instant 1x spin\n§eRight-Click Boss Key §f- Open Quick Spin Menu (x1/x5/x10/All)\n§e/viewchestboss §f- View crate rates");
            return true;
        }
        if ((cmd.equals("quai") || cmd.equals("boss")) && s instanceof Player) { World w = getArena(); if (w != null) ((Player) s).teleport(new Location(w, 0.5, 4.0, 25.0, 180f, 0f)); return true; }
        if (cmd.equals("xemruongquai") || cmd.equals("viewchestboss")) { s.sendMessage("§6[Tỉ Lệ Rương Boss] §c2% Vũ Khí §7| §64% Sách I §7| §e8% Sách II §7| §b18% 4 Kim Cương §7| §618% 2 Táo Vàng §7| §a15% 16 XP §7| §735% Đồ Xui"); return true; }
        if ((cmd.equals("quayruong") || cmd.equals("randomchest")) && s instanceof Player) {
            Player pl = (Player) s; boolean isEn = cmd.equals("randomchest");
            if (ag.isEmpty()) { pl.sendMessage(isEn ? "§cUsage: §e/randomchest <pumpkin|frost|dragon|reaper>" : "§cCú pháp: §e/quayruong <bingo|bang|rong|thanchet>"); return true; }
            String a0 = ag.get(0).toLowerCase();
            String norm = a0.equals("frost") ? "bang" : (a0.equals("dragon") ? "rong" : (a0.equals("reaper") ? "thanchet" : (a0.equals("pumpkin") ? "bingo" : a0)));
            if (!Arrays.asList("bingo", "bang", "rong", "thanchet").contains(norm)) { pl.sendMessage("§cTên không hợp lệ!"); return true; }
            ItemStack hand = pl.getInventory().getItemInMainHand();
            if (!kType(hand).equals(norm)) { pl.sendMessage(isEn ? "§cHold matching Boss Key!" : "§cCầm đúng loại Key (" + norm.toUpperCase() + ") trên tay!"); return true; }
            hand.setAmount(hand.getAmount() - 1);
            ItemStack rw = rollCrateItem(norm, vi(pl));
            for (ItemStack left : pl.getInventory().addItem(rw).values()) pl.getWorld().dropItemNaturally(pl.getLocation(), left);
            String wn = rw.hasItemMeta() && rw.getItemMeta().hasDisplayName() ? rw.getItemMeta().getDisplayName() : (rw.getAmount() + "x " + rw.getType().name());
            pl.playSound(pl.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.3f);
            pl.sendMessage(isEn ? "§6§l[BOSS CRATE] §aWon: " + wn : "§6§l[RƯƠNG BOSS] §aTrúng thưởng: " + wn);
            return true;
        }
        if (s instanceof Player && !((Player) s).isOp()) return true;
        if (cmd.equals("setruongbian") && s instanceof Player) {
            Player pl = (Player) s; org.bukkit.block.Block tb = pl.getTargetBlockExact(5);
            if (tb == null || tb.getType() == Material.AIR) { pl.sendMessage("§cHãy nhìn thẳng vào Rương ở Spawn rồi gõ §e/setruongbian§c!"); return true; }
            getConfig().set("chest.world", tb.getWorld().getName()); getConfig().set("chest.x", tb.getX()); getConfig().set("chest.y", tb.getY()); getConfig().set("chest.z", tb.getZ()); saveConfig();
            pl.sendMessage("§6§l[CHILL MC] §aĐã lưu Rương Bí Ẩn tại §e" + tb.getX() + ", " + tb.getY() + ", " + tb.getZ()); return true;
        }
        if (cmd.equals("taoboss") || cmd.equals("spawnboss")) { spawnMainBoss(); return true; }
        if (cmd.equals("givevp") && !ag.isEmpty()) {
            Player t = (s instanceof Player) ? (Player) s : null; String k = ag.get(0).toLowerCase(); int am = 1;
            if (Bukkit.getPlayer(ag.get(0)) != null && ag.size() >= 2) { t = Bukkit.getPlayer(ag.get(0)); k = ag.get(1).toLowerCase(); if (ag.size() >= 3) try { am = Integer.parseInt(ag.get(2)); } catch (Exception x) {} }
            else if (ag.size() >= 2) try { am = Integer.parseInt(ag.get(1)); } catch (Exception x) {}
            if (t != null) {
                boolean v = vi(t); am = Math.max(1, Math.min(64, am));
                if (k.equals("cungadmin")) { t.getInventory().addItem(mkAdminBow()); final Player ft = t; Bukkit.getScheduler().runTaskLater(this, () -> syncAdminArrow(ft, ft.getInventory().getItemInMainHand()), 2L); }
                else if (k.equals("kiemadminyeu")) { t.getInventory().addItem(mkAdminSword(true)); }
                else if (k.equals("kiemadmin")) { t.getInventory().addItem(mkAdminSword(false)); }
                else if (k.contains("yeu")) { giveWeakAdminArmor(t); t.setHealth(t.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue()); }
                else if (k.contains("fullgiapadmin") || k.contains("giapadmin")) { giveFullAdminArmor(t); t.setHealth(t.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue()); }
                                else if (k.contains("bian") || k.contains("mystery") || k.equals("key")) t.getInventory().addItem(mkMysteryKey(am, v));
                else if (k.startsWith("key")) t.getInventory().addItem(mkBossKey(k.replace("key", ""), am, v));
                else if (k.equals("sach1")) t.getInventory().addItem(mkBook(1, v));
                else if (k.equals("sach2")) t.getInventory().addItem(mkBook(2, v));
                else { ItemStack w = mkWeapon(k, v); w.setAmount(am); t.getInventory().addItem(w); }
                s.sendMessage("§6§l[CHILL MC] §aĐã trao §e" + am + "x " + k + " §acho §f" + t.getName());
            }
            return true;
        }
        if ((cmd.equals("capdcsuaspawn") || cmd.equals("xoadcsuaspawn")) && !ag.isEmpty()) {
            String tn = ag.get(0).toLowerCase();
            if (cmd.equals("capdcsuaspawn")) { ed.add(tn); s.sendMessage("§6§l[CHILL MC] §aĐã CẤP quyền sửa sảnh cho §f" + tn); }
            else { ed.remove(tn); s.sendMessage("§6§l[CHILL MC] §cĐã XÓA quyền sửa sảnh của §f" + tn); }
            return true;
        }
        return true;
    }
}
