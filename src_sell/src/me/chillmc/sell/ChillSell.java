package me.chillmc.sell;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;

public class ChillSell extends JavaPlugin implements Listener {
    
    @Override
    public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, this);
    }

    private boolean isSpecialOrServerItem(ItemStack it) {
        if (it == null || it.getType() == Material.AIR) return true;
        Material m = it.getType();
        if (m == Material.ENCHANTED_BOOK || m == Material.BOOK || m == Material.WRITTEN_BOOK || m == Material.WRITABLE_BOOK) return true;
        if (m == Material.NETHER_STAR || m == Material.TRIPWIRE_HOOK || m == Material.FIRE_CHARGE || m == Material.SNOWBALL || m == Material.BONE) return true;
        if (it.hasItemMeta()) {
            ItemMeta meta = it.getItemMeta();
            if (meta.hasDisplayName() || meta.hasLore() || meta.isUnbreakable() || meta.hasEnchants()) return true;
        }
        return false;
    }

    private double getItemPrice(ItemStack it) {
        if (isSpecialOrServerItem(it)) return 0.0;
        Material m = it.getType();
        String name = m.name();

        if (name.endsWith("_SWORD") || name.endsWith("_AXE") || name.endsWith("_PICKAXE") || name.endsWith("_SHOVEL") || name.endsWith("_HOE")
         || name.endsWith("_HELMET") || name.endsWith("_CHESTPLATE") || name.endsWith("_LEGGINGS") || name.endsWith("_BOOTS") || m == Material.BOW || m == Material.CROSSBOW) {
            if (it.getItemMeta() instanceof Damageable) {
                int maxDur = m.getMaxDurability();
                int dmg = ((Damageable) it.getItemMeta()).getDamage();
                if (maxDur > 0 && (maxDur - dmg) * 2 < maxDur) return 0.0;
            }
            return 25.0;
        }

        if (name.contains("SEEDS") || m == Material.WHEAT || m == Material.CARROT || m == Material.POTATO || m == Material.POISONOUS_POTATO || m == Material.ROTTEN_FLESH || m == Material.BEETROOT || m == Material.NETHER_WART || m == Material.COCOA_BEANS) {
            return 4.0;
        }

        if (m.isBlock() && m != Material.SPAWNER && m != Material.BEDROCK && m != Material.BARRIER && !name.contains("SHULKER_BOX")) {
            return 5.0;
        }

        return 0.0;
    }

    @EventHandler
    public void onCloseSellGui(InventoryCloseEvent e) {
        if (!e.getView().getTitle().contains("BÁN ĐỒ NHANH")) return;
        if (!(e.getPlayer() instanceof Player)) return;
        Player p = (Player) e.getPlayer();
        double total = 0.0;
        int soldCount = 0, returnedCount = 0;

        for (ItemStack it : e.getInventory().getContents()) {
            if (it == null || it.getType() == Material.AIR) continue;
            double unitPrice = getItemPrice(it);
            if (unitPrice > 0.0) {
                total += unitPrice * it.getAmount();
                soldCount += it.getAmount();
            } else {
                returnedCount += it.getAmount();
                for (ItemStack left : p.getInventory().addItem(it).values()) {
                    p.getWorld().dropItemNaturally(p.getLocation(), left);
                }
            }
        }

        if (total > 0.0) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "eco give " + p.getName() + " " + (int) total);
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.3f);
            p.sendMessage("§6§l[CHILL MC] §aĐã bán §e" + soldCount + " §avật phẩm và nhận được §e" + (int) total + "$§a!");
        }
        if (returnedCount > 0) {
            p.sendMessage("§e§l[CHILL MC] §7Đã trả lại §f" + returnedCount + " §7vật phẩm không hợp lệ (đồ hư >50%, sách phù phép hoặc đồ đặc biệt).");
        }
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        if (!(s instanceof Player)) return true;
        Player p = (Player) s;
        Inventory inv = Bukkit.createInventory(null, 54, "§2§l* BÁN ĐỒ NHANH (/SELLGUI) *");
        p.openInventory(inv);
        p.sendMessage("§6§l[CHILL MC] §fBỏ §aKhối, Hạt giống, Dụng cụ/Giáp (>=50% độ bền) §fvào rương rồi đóng lại để nhận tiền!");
        return true;
    }
}
