package dev.example.crown;

import io.papermc.paper.command.brigadier.*;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemEnchantments;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.*;
import org.bukkit.scoreboard.Team;
import java.util.UUID;

public class CrownPlugin extends JavaPlugin implements Listener {
    private static final String KING_TEAM = "crownmace_king";
    private UUID kingUuid;
    private int bonusHearts = 0;
    private boolean kingKilledPendingClaim = false;
    private Team kingTeam;

    @Override
    public void onEnable() {
        var main = Bukkit.getScoreboardManager().getMainScoreboard();
        kingTeam = main.getTeam(KING_TEAM) != null ? main.getTeam(KING_TEAM) : main.registerNewTeam(KING_TEAM);
        kingTeam.color(NamedTextColor.GOLD);
        getServer().getPluginManager().registerEvents(this, this);
        registerCommands();
        Bukkit.getScheduler().runTaskTimer(this, this::tickTracker, 5L, 5L);
    }

    @Override
    public void onDisable() {
        for (Player p : Bukkit.getOnlinePlayers()) resetKingBonuses(p);
    }

    private void registerCommands() {
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            Commands cmds = event.registrar();
            cmds.register("setking", "Give the Royal Mace to a player", (stack, args) -> {
                if (!stack.getSender().hasPermission("crownmace.admin")) return;
                Player t = args.length > 0 ? Bukkit.getPlayerExact(args[0]) : (stack.getSender() instanceof Player p ? p : null);
                if (t == null) return;
                purgeAllMaces();
                kingKilledPendingClaim = false;
                t.getInventory().addItem(createKingMace());
                syncKing();
            });
            cmds.register("clearcrown", "Remove the Royal Mace from play", (stack, args) -> {
                if (!stack.getSender().hasPermission("crownmace.admin")) return;
                purgeAllMaces();
                kingKilledPendingClaim = false;
                syncKing();
            });
        });
    }

    private ItemStack createKingMace() {
        ItemStack mace = ItemStack.of(Material.MACE);
        mace.setData(DataComponentTypes.CUSTOM_NAME, Component.text("Royal Mace", NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        mace.setData(DataComponentTypes.ENCHANTMENTS, ItemEnchantments.itemEnchantments().add(Enchantment.WIND_BURST, 1).add(Enchantment.DENSITY, 5));
        mace.setData(DataComponentTypes.UNBREAKABLE);
        return mace;
    }

    private boolean hasMace(Player p) {
        for (ItemStack item : p.getInventory().getContents()) {
            if (item != null && item.getType() == Material.MACE) return true;
        }
        return false;
    }
    private void applyKingHealth(Player p) {
        var attr = p.getAttribute(Attribute.MAX_HEALTH);
        if (attr != null) {
            double maxHp = 20.0 + (bonusHearts * 2.0);
            attr.setBaseValue(maxHp);
            p.setHealth(Math.min(maxHp, p.getHealth() + 2.0));
        }
    }

    private void grantRoyalBuffs(Player p) {
        p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 400, 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 2400, 3));
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 6000, 0));
        p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 6000, 0));
        p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 2400, 0));
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 2400, 0));
    }

    private void resetKingBonuses(Player p) {
        p.setGlowing(false);
        kingTeam.removeEntity(p);
        var attr = p.getAttribute(Attribute.MAX_HEALTH);
        if (attr != null) attr.setBaseValue(20.0);
        if (p.getHealth() > 20.0) p.setHealth(20.0);
        p.removePotionEffect(PotionEffectType.REGENERATION);
        p.removePotionEffect(PotionEffectType.ABSORPTION);
        p.removePotionEffect(PotionEffectType.RESISTANCE);
        p.removePotionEffect(PotionEffectType.FIRE_RESISTANCE);
        p.removePotionEffect(PotionEffectType.STRENGTH);
        p.removePotionEffect(PotionEffectType.SPEED);
    }

    private Item findDroppedMace() {
        for (World w : Bukkit.getWorlds()) {
            for (Item item : w.getEntitiesByClass(Item.class)) {
                if (item.getItemStack().getType() == Material.MACE) return item;
            }
        }
        return null;
    }

    private void purgeAllMaces() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.getInventory().remove(Material.MACE);
            if (p.getInventory().getItemInOffHand().getType() == Material.MACE) p.getInventory().setItemInOffHand(null);
            if (p.getItemOnCursor().getType() == Material.MACE) p.setItemOnCursor(null);
        }
        for (World w : Bukkit.getWorlds()) {
            for (Item item : w.getEntitiesByClass(Item.class)) {
                if (item.getItemStack().getType() == Material.MACE) item.remove();
            }
        }
    }

    private void tickTracker() {
        syncKing();
        if (kingUuid == null) {
            Item dropped = findDroppedMace();
            if (dropped != null) {
                protectDroppedMace(dropped);
                spawnBeam(dropped.getLocation());
            }
        }
    }

    private void protectDroppedMace(Item item) {
        item.setInvulnerable(true);
        item.setUnlimitedLifetime(true);
        item.setGlowing(true);
        if (item.getLocation().getY() < item.getWorld().getMinHeight()) {
            Location safe = item.getWorld().getHighestBlockAt(item.getLocation()).getLocation().add(0.5, 1.5, 0.5);
            item.teleport(safe);
        }
    }

    private void spawnBeam(Location base) {
        World w = base.getWorld();
        var goldDust = new Particle.DustOptions(Color.fromRGB(255, 200, 0), 2.0f);
        for (double y = 0; y <= 60; y += 1.5) {
            w.spawnParticle(Particle.DUST, base.getX(), base.getY() + y, base.getZ(), 2, 0.15, 0.1, 0.15, 0, goldDust);
        }
        w.spawnParticle(Particle.END_ROD, base.getX(), base.getY() + 0.5, base.getZ(), 3, 0.25, 0.5, 0.25, 0.02);
    }

    private void scheduleSync() { Bukkit.getScheduler().runTask(this, this::syncKing); }

    private void syncKing() {
        Player holder = null;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (hasMace(p) || p.getItemOnCursor().getType() == Material.MACE) { holder = p; break; }
        }
        UUID nextUuid = holder != null ? holder.getUniqueId() : null;
        if ((kingUuid == null && nextUuid == null) || (kingUuid != null && kingUuid.equals(nextUuid))) return;

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!p.getUniqueId().equals(nextUuid)) resetKingBonuses(p);
        }
        kingUuid = nextUuid;
        bonusHearts = 0;
        if (holder != null) {
            holder.setGlowing(true);
            kingTeam.addEntity(holder);
            applyKingHealth(holder);
            if (kingKilledPendingClaim) {
                grantRoyalBuffs(holder);
                kingKilledPendingClaim = false;
                Bukkit.broadcast(Component.text(holder.getName() + " claimed the fallen King's Mace with royal blessings!", NamedTextColor.GOLD));
            } else {
                Bukkit.broadcast(Component.text(holder.getName() + " picked up the Royal Mace and is now King!", NamedTextColor.GOLD));
            }
        } else {
            Bukkit.broadcast(Component.text("The Royal Mace has been dropped—the throne is open!", NamedTextColor.GOLD));
        }
    }

    @EventHandler public void onJoin(PlayerJoinEvent e) { resetKingBonuses(e.getPlayer()); scheduleSync(); }
    @EventHandler public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        if (hasMace(p)) {
            p.getInventory().remove(Material.MACE);
            if (p.getInventory().getItemInOffHand().getType() == Material.MACE) p.getInventory().setItemInOffHand(null);
            Item dropped = p.getWorld().dropItemNaturally(p.getLocation(), createKingMace());
            protectDroppedMace(dropped);
        }
        resetKingBonuses(p);
        scheduleSync();
    }
    @EventHandler public void onDrop(PlayerDropItemEvent e) {
        if (e.getItemDrop().getItemStack().getType() == Material.MACE) {
            protectDroppedMace(e.getItemDrop());
            scheduleSync();
        }
    }
    @EventHandler public void onPickup(EntityPickupItemEvent e) {
        if (e.getItem().getItemStack().getType() != Material.MACE) return;
        if (!(e.getEntity() instanceof Player)) { e.setCancelled(true); return; }
        scheduleSync();
    }
    @EventHandler public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Player killer = victim.getKiller();

        if (kingUuid != null && kingUuid.equals(victim.getUniqueId())) {
            resetKingBonuses(victim);
            kingUuid = null;
            bonusHearts = 0;
            kingKilledPendingClaim = true;
            Bukkit.broadcast(Component.text("👑 King " + victim.getName() + " has been slain! Claim the Royal Mace for royal blessings!", NamedTextColor.RED));
        } else if (killer != null && !killer.equals(victim) && kingUuid != null && kingUuid.equals(killer.getUniqueId())) {
            if (bonusHearts < 10) bonusHearts++;
            applyKingHealth(killer);
            grantRoyalBuffs(killer);
            int totalHearts = 10 + bonusHearts;
            killer.sendMessage(Component.text("👑 Royal Kill! You now have " + totalHearts + " hearts and refreshed royal buffs!", NamedTextColor.GOLD));
        }
        scheduleSync();
    }
    @EventHandler public void onItemDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Item item && item.getItemStack().getType() == Material.MACE) e.setCancelled(true);
    }

    @EventHandler public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        boolean externalOpen = top.getType() != InventoryType.CRAFTING && top.getType() != InventoryType.PLAYER;
        ItemStack cur = e.getCurrentItem(), cursor = e.getCursor();
        boolean involvesMace = (cur != null && cur.getType() == Material.MACE) || (cursor != null && cursor.getType() == Material.MACE);
        if (e.getClick() == ClickType.NUMBER_KEY && e.getWhoClicked() instanceof Player p) {
            ItemStack hotbar = p.getInventory().getItem(e.getHotbarButton());
            if (hotbar != null && hotbar.getType() == Material.MACE) involvesMace = true;
        }
        if (involvesMace && (externalOpen || e.isRightClick())) e.setCancelled(true);
        scheduleSync();
    }
    @EventHandler public void onDrag(InventoryDragEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (e.getOldCursor().getType() == Material.MACE && top.getType() != InventoryType.CRAFTING && top.getType() != InventoryType.PLAYER) e.setCancelled(true);
        scheduleSync();
    }
    @EventHandler public void onHopper(InventoryMoveItemEvent e) { if (e.getItem().getType() == Material.MACE) e.setCancelled(true); }
    @EventHandler public void onFrame(PlayerInteractEntityEvent e) {
        if (e.getRightClicked() instanceof ItemFrame && e.getPlayer().getInventory().getItem(e.getHand()).getType() == Material.MACE) e.setCancelled(true);
    }
    @EventHandler public void onCraft(PrepareItemCraftEvent e) { if (e.getInventory().getResult() != null && e.getInventory().getResult().getType() == Material.MACE) e.getInventory().setResult(null); }
    @EventHandler public void onAutoCraft(CrafterCraftEvent e) { if (e.getResult().getType() == Material.MACE) e.setCancelled(true); }
}
