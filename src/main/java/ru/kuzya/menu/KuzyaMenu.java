package ru.kuzya.menu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/** /menu — всё, что есть на сервере, в одном меню, плюс донат-меню и справка по механикам. */
public final class KuzyaMenu extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {
    private static final class Holder implements InventoryHolder {
        final Map<Integer, String> actions = new HashMap<>();
        Inventory inv;

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    private NamespacedKey npcKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        npcKey = new NamespacedKey(this, "info_npc");
        Bukkit.getPluginManager().registerEvents(this, this);
        if (getCommand("menu") != null) {
            getCommand("menu").setExecutor(this);
            getCommand("menu").setTabCompleter(this);
        }
        getLogger().info("KuzyaMenu включён.");
    }

    // ---------- Чтение настроек других плагинов (без зависимости при компиляции) ----------

    private int cfgInt(String plugin, String path, int def) {
        Plugin p = Bukkit.getPluginManager().getPlugin(plugin);
        return p == null ? def : p.getConfig().getInt(path, def);
    }

    private double cfgDouble(String plugin, String path, double def) {
        Plugin p = Bukkit.getPluginManager().getPlugin(plugin);
        return p == null ? def : p.getConfig().getDouble(path, def);
    }

    private boolean eligibleAuction(Player p) {
        return p.hasPermission("region.tier.kuzya") || p.hasPermission("auction.remote");
    }

    // ---------- Помощники ----------

    private ItemStack item(Material m, String name, List<String> lore) {
        ItemStack i = new ItemStack(m);
        ItemMeta mt = i.getItemMeta();
        mt.displayName(T.c(name));
        List<Component> l = new ArrayList<>();
        for (String x : lore) l.add(T.c(x));
        mt.lore(l);
        i.setItemMeta(mt);
        return i;
    }

    private List<String> lore(String... s) {
        return new ArrayList<>(List.of(s));
    }

    private Holder newMenu(String title, int size) {
        Holder h = new Holder();
        h.inv = Bukkit.createInventory(h, size, T.m(title));
        for (int i = 0; i < size; i++) h.inv.setItem(i, item(Material.GRAY_STAINED_GLASS_PANE, " ", List.of()));
        return h;
    }

    private void put(Holder h, int slot, ItemStack it, String action) {
        h.inv.setItem(slot, it);
        if (action != null) h.actions.put(slot, action);
    }

    // ---------- Главное меню ----------

    public void openMain(Player p) {
        Holder h = newMenu("&8&lPOHMELIECRAFT &8— меню", 54);
        put(h, 10, item(Material.CHEST, "&6Магазин", lore("&7Купить предметы за коины.", "", "&eКлик")), "console:kshop open %p");
        put(h, 11, item(Material.EMERALD, "&aСкупщик", lore("&7Продать предметы за коины.", "", "&eКлик")), "console:kshop buyer %p");
        if (eligibleAuction(p)) {
            put(h, 12, item(Material.GOLD_BLOCK, "&bАукцион", lore("&7Торговля между игроками.", "", "&eКлик")), "cmd:ah");
        } else {
            put(h, 12, item(Material.BARRIER, "&cАукцион", lore("&7Доступно только от &dКУЗИ&7.", "&7Остальные пользуются аукционом", "&7у NPC-аукциониста.", "", "&7Узнать про КУЗЮ: &f/menu → Донат")), "msg:&cУдалённый аукцион доступен только от КУЗИ. Обычный аукцион — у NPC-аукциониста на спавне.");
        }
        put(h, 13, item(Material.GRASS_BLOCK, "&2Мой регион", lore("&7Меню твоего привата.", "&7Если региона нет — получишь мишень.", "", "&eКлик")), "cmd:region menu");
        put(h, 14, item(Material.WHITE_BANNER, "&dКлан", lore("&7Создать клан, база, участники.", "", "&eКлик")), "cmd:clan");
        put(h, 15, item(Material.ELYTRA, "&bПолёт в регионе", lore("&7/polet — от Premium,", "&7на базе клана, если куплено.", "", "&eКлик — включить/выключить")), "cmd:polet");
        put(h, 16, item(Material.TOTEM_OF_UNDYING, "&dНеуязвимость", lore("&7/neuyaz — КУЗЯ, в своём регионе,", "&7на базе клана, если куплено.", "", "&eКлик — включить/выключить")), "cmd:neuyaz");

        put(h, 19, item(Material.GOLD_NUGGET, "&6Мой баланс", lore("&7Коины и донат-баланс.", "", "&eКлик")), "cmd:coins");
        put(h, 20, item(Material.GOLD_INGOT, "&eТоп богачей", lore("&7Топ-10 по коинам.", "", "&eКлик")), "cmd:baltop");
        put(h, 21, item(Material.CHEST_MINECART, "&aНаграды за время", lore("&71, 2, 5 ... 1000 часов игры.", "", "&eКлик")), "cmd:rewards");
        put(h, 22, item(Material.COMPASS, "&bСпавн", lore("&7Телепорт на спавн.", "", "&eКлик")), "cmd:spawn");
        put(h, 23, item(Material.BOOKSHELF, "&aМир гайдов", lore("&7Обучение. Там все летают", "&7и никто не умирает.", "", "&eКлик")), "cmd:guides");
        put(h, 24, item(Material.OAK_SIGN, "&7Скорборд", lore("&7Включить/выключить табличку справа.", "", "&eКлик")), "cmd:scoreboard");

        put(h, 28, item(Material.CHEST, "&6Обмен с игроком", lore("&7Безопасный обмен предметами,", "&7коинами и донатом.", "", "&eКлик — как пользоваться")), "msg:&6Напиши &f/trade <ник>&6 — игрок получит кнопку «Принять».");
        put(h, 29, item(Material.IRON_SWORD, "&cДуэль", lore("&7Бой 1 на 1 на отдельной арене,", "&7можно со ставкой.", "", "&eКлик — как пользоваться")), "msg:&6Напиши &f/duel <ник>&6, выбери режим и ставку.");
        put(h, 30, item(Material.PAPER, "&7Защита новичка", lore("&7Первые 2 часа игры PvP отключено.", "&7Отказаться: /pvp confirm")), "cmd:pvp");

        put(h, 32, item(Material.BOOK, "&eКак всё работает", lore("&7Справка по механикам сервера.", "", "&eКлик")), "menu:info");
        put(h, 34, item(Material.DIAMOND, "&a&lДонат", lore("&7Привилегии и чем они отличаются.", "", "&eКлик")), "menu:donate");
        put(h, 49, item(Material.BARRIER, "&cЗакрыть", List.of()), "close");
        p.openInventory(h.inv);
    }

    // ---------- Справка ----------

    public void openInfo(Player p) {
        Holder h = newMenu("&8Как всё работает", 45);
        int rm = cfgInt("KuzyaRegions", "sizes.default", 30);
        put(h, 10, item(Material.GRASS_BLOCK, "&2Приваты", lore(
                "&7Команда &f/region &7даёт мишень. Поставь её —",
                "&7получишь свой регион радиусом &f" + rm + " &7блоков",
                "&7(у привилегий больше). Никто чужой не сможет",
                "&7строить, ломать и открывать сундуки.",
                "&7Клик по мишени — меню: друзья, настройки,",
                "&7улучшения (сердца и эффекты).",
                "&7Один регион на игрока, только в основном мире.")), null);
        put(h, 11, item(Material.GOLD_NUGGET, "&6Коины и мобы", lore(
                "&7Коины падают за убийство мобов (и пассивных).",
                "&7Привилегия умножает награду, клан — тоже",
                "&7(множители перемножаются).",
                "&7Трать в магазине, на аукционе, на улучшения.",
                "&7Передать: &f/coinpay <ник> <сумма>")), null);
        put(h, 12, item(Material.EMERALD, "&aМагазин и скупщик", lore(
                "&7Продавец продаёт товары за коины.",
                "&7Скупщик каждые несколько часов называет",
                "&7новый список предметов и цены. Чем выше",
                "&7привилегия — тем чаще обновление.",
                "&7Донат-баланс ($) тратится на кейсы.")), null);
        put(h, 13, item(Material.GOLD_BLOCK, "&bАукцион", lore(
                "&7Игроки продают предметы друг другу за коины",
                "&7и размещают заявки на скупку (за коины или $).",
                "&7Лот висит " + cfgInt("KuzyaAuction", "auction.lot-hours", 24) + " ч, потом уходит в хранилище.",
                "&7Удалённо &f/ah &7— только КУЗЯ, остальным",
                "&7— у NPC-аукциониста.")), null);
        put(h, 14, item(Material.WHITE_BANNER, "&dКланы", lore(
                "&7Создание клана — &f250 000 &7коинов.",
                "&7Имя до 8 символов, можно с цветом.",
                "&7У клана база радиусом от &f50 &7блоков, общие",
                "&7настройки, полёт и неуязвимость на базе,",
                "&7бонус к деньгам с мобов до ×1.25.",
                "&7Мест в клане: 5, каждое следующее платное.",
                "&7Война кланов — скоро.")), null);
        put(h, 15, item(Material.OBSIDIAN, "&5Портал", lore(
                "&7На спавне портал: у кого нет региона —",
                "&7кидает в случайное место мира,",
                "&7у кого есть — прямо домой.")), null);
        put(h, 16, item(Material.GOLDEN_APPLE, "&cУлучшения", lore(
                "&7В меню мишени региона: до +3 сердец (коины)",
                "&7и эффекты региона: скорость, регенерация,",
                "&7сила, спешка и другие. Тяжёлые эффекты",
                "&7можно купить и за донат.")), null);
        put(h, 19, item(Material.IRON_SWORD, "&cДуэли и обмен", lore(
                "&7&f/duel <ник> &7— бой на отдельной арене,",
                "&7режимы и ставки на выбор.",
                "&7&f/trade <ник> &7— обмен без обмана:",
                "&7предметы, коины и $.")), null);
        put(h, 20, item(Material.CHEST_MINECART, "&aНаграды", lore(
                "&7&f/rewards &7— награды за часы игры.",
                "&7На 1000 часов — КУЗЯ навсегда.")), null);
        put(h, 21, item(Material.SHIELD, "&eЗащита новичка", lore(
                "&7Первые 2 часа игры по тебе и от тебя",
                "&7PvP не проходит. Отказаться: &f/pvp confirm")), null);
        put(h, 40, item(Material.ARROW, "&7« Назад", List.of()), "menu:main");
        p.openInventory(h.inv);
    }

    // ---------- Донат ----------

    private String num(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.2f", v);
    }

    public void openDonate(Player p) {
        Holder h = newMenu("&8Привилегии", 36);
        String[][] g = {{"default", "Игрок", "&7", "GRAY_DYE"}, {"vip", "Вип", "&a", "LIME_DYE"},
            {"premium", "Премиум", "&6", "ORANGE_DYE"}, {"kuzya", "КУЗЯ", "&d", "MAGENTA_DYE"}};
        int[] slots = {10, 12, 14, 16};
        for (int i = 0; i < g.length; i++) {
            String k = g[i][0];
            Material m = Material.matchMaterial(g[i][3]);
            List<String> l = new ArrayList<>();
            l.add("&7Радиус региона: &f" + cfgInt("KuzyaRegions", "sizes." + k, 30) + " &7блоков");
            l.add("&7Скупщик обновляется раз в &f" + num(cfgDouble("KuzyaShop", "groups." + k + ".refresh-hours", 8)) + " ч");
            l.add("&7Предметов у скупщика: &f" + cfgInt("KuzyaShop", "groups." + k + ".buyer-items", 16));
            l.add("&7Деньги с мобов: &fx" + num(cfgDouble("KuzyaShop", "groups." + k + ".income-multiplier", 1.0)));
            l.add("&7Лотов на аукционе: &f" + cfgInt("KuzyaAuction", "auction.lot-limits." + k, 7));
            l.add("&7Заявок на скупку: &f" + cfgInt("KuzyaAuction", "auction.order-limits." + k, 5));
            l.add("&7Удалённый &f/ah&7: " + (k.equals("kuzya") ? "&aда" : "&cнет"));
            l.add("&7Полёт &f/polet&7: " + (k.equals("premium") || k.equals("kuzya") ? "&aда" : "&cнет"));
            l.add("&7Неуязвимость &f/neuyaz&7: " + (k.equals("kuzya") ? "&aда" : "&cнет"));
            l.add("&7Закрыть вход в регион: " + (k.equals("premium") || k.equals("kuzya") ? "&aда" : "&cнет"));
            l.add("&7Без мобов, без урона, без голода,");
            l.add("&7вечный день в регионе: " + (k.equals("kuzya") ? "&aда" : "&cнет"));
            put(h, slots[i], item(m == null ? Material.PAPER : m, g[i][2] + "&l" + g[i][1], l), null);
        }
        put(h, 31, item(Material.EMERALD, "&a&lКупить привилегию",
                lore("&7Сайт доната: &f" + getConfig().getString("donate-site", "pohmeliecraft.fun"), "", "&eКлик — ссылка в чат")), "link");
        put(h, 27, item(Material.ARROW, "&7« Назад", List.of()), "menu:main");
        p.openInventory(h.inv);
    }

    // ---------- Клики ----------

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        String a = h.actions.get(e.getRawSlot());
        if (a == null) return;
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.2f);
        if (a.equals("close")) {
            p.closeInventory();
        } else if (a.equals("menu:main")) {
            openMain(p);
        } else if (a.equals("menu:info")) {
            openInfo(p);
        } else if (a.equals("menu:donate")) {
            openDonate(p);
        } else if (a.equals("link")) {
            p.closeInventory();
            String site = getConfig().getString("donate-site", "pohmeliecraft.fun");
            p.sendMessage(T.m("&aДонат-магазин: ").append(T.m("&f&n" + site).clickEvent(ClickEvent.openUrl("https://" + site))));
        } else if (a.startsWith("msg:")) {
            p.closeInventory();
            p.sendMessage(T.m(a.substring(4)));
        } else if (a.startsWith("cmd:")) {
            p.closeInventory();
            final String c = a.substring(4);
            Bukkit.getScheduler().runTask(this, () -> p.performCommand(c));
        } else if (a.startsWith("console:")) {
            p.closeInventory();
            final String c = a.substring(8).replace("%p", p.getName());
            Bukkit.getScheduler().runTask(this, () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), c));
        }
    }

    // ---------- NPC справки ----------

    @EventHandler(priority = EventPriority.HIGH)
    public void onNpc(PlayerInteractEntityEvent e) {
        if (!e.getRightClicked().getPersistentDataContainer().has(npcKey, PersistentDataType.BYTE)) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        openInfo(e.getPlayer());
    }

    // ---------- Команда ----------

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!(s instanceof Player p)) {
            s.sendMessage("Только для игроков.");
            return true;
        }
        if (a.length == 0) {
            openMain(p);
            return true;
        }
        switch (a[0].toLowerCase(Locale.ROOT)) {
            case "info":
                openInfo(p);
                break;
            case "donate":
            case "донат":
                openDonate(p);
                break;
            case "npc":
                if (!p.hasPermission("menu.admin")) {
                    p.sendMessage(T.m("&cНет прав."));
                    break;
                }
                npc(p, a);
                break;
            default:
                openMain(p);
                break;
        }
        return true;
    }

    private void npc(Player p, String[] a) {
        if (a.length > 1 && a[1].equalsIgnoreCase("create")) {
            Villager v = (Villager) p.getWorld().spawnEntity(p.getLocation(), EntityType.VILLAGER);
            v.setAI(false);
            v.setInvulnerable(true);
            v.setSilent(true);
            v.setPersistent(true);
            v.setRemoveWhenFarAway(false);
            v.customName(T.m("&e&lИнформация &7(клик)"));
            v.setCustomNameVisible(true);
            v.getPersistentDataContainer().set(npcKey, PersistentDataType.BYTE, (byte) 1);
            p.sendMessage(T.m("&aNPC-справочник создан."));
        } else if (a.length > 1 && a[1].equalsIgnoreCase("remove")) {
            org.bukkit.entity.Entity best = null;
            double bd = 25;
            for (org.bukkit.entity.Entity en : p.getNearbyEntities(5, 5, 5)) {
                if (!en.getPersistentDataContainer().has(npcKey, PersistentDataType.BYTE)) continue;
                double d = en.getLocation().distanceSquared(p.getLocation());
                if (d < bd) {
                    bd = d;
                    best = en;
                }
            }
            if (best == null) p.sendMessage(T.m("&cРядом нет NPC-справочника."));
            else {
                best.remove();
                p.sendMessage(T.m("&aNPC удалён."));
            }
        } else {
            p.sendMessage(T.m("&e/menu npc create|remove"));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) out.addAll(List.of("info", "donate"));
        return out;
    }
}
