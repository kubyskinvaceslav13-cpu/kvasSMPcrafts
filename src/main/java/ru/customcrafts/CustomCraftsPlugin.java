package ru.customcrafts;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class CustomCraftsPlugin extends JavaPlugin implements Listener, CommandExecutor {

    private final Map<String, CustomRecipeData> recipes = new LinkedHashMap<>();
    private File recipesDir;

    private static final int[] GRID_SLOTS = {10, 11, 12, 19, 20, 21, 28, 29, 30};
    private static final int RESULT_SLOT = 24;
    private static final int SAVE_SLOT = 40;
    private static final int BACK_SLOT = 40;

    @Override
    public void onEnable() {
        recipesDir = new File(getDataFolder(), "recipes");
        if (!recipesDir.exists()) {
            recipesDir.mkdirs();
        }
        getServer().getPluginManager().registerEvents(this, this);
        if (getCommand("crafts") != null) getCommand("crafts").setExecutor(this);
        if (getCommand("craftadmin") != null) getCommand("craftadmin").setExecutor(this);
        loadRecipes();
        getLogger().info("CustomCrafts успешно запущен! Загружено рецептов: " + recipes.size());
    }

    private void loadRecipes() {
        recipes.clear();
        File[] files = recipesDir.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) return;

        for (File file : files) {
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
            String id = file.getName().replace(".yml", "");
            ItemStack result = cfg.getItemStack("result");
            if (result == null) continue;

            ItemStack[] matrix = new ItemStack[9];
            for (int i = 0; i < 9; i++) {
                matrix[i] = cfg.getItemStack("matrix." + i);
            }
            CustomRecipeData data = new CustomRecipeData(id, result, matrix);
            recipes.put(id, data);
            registerBukkitRecipe(data);
        }
    }

    private void registerBukkitRecipe(CustomRecipeData data) {
        NamespacedKey key = new NamespacedKey(this, "cc_" + data.id.toLowerCase());
        Bukkit.removeRecipe(key);

        ShapedRecipe recipe = new ShapedRecipe(key, data.result);
        char[] chars = {'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'I'};

        StringBuilder r1 = new StringBuilder();
        StringBuilder r2 = new StringBuilder();
        StringBuilder r3 = new StringBuilder();

        for (int i = 0; i < 9; i++) {
            char ch = (data.matrix[i] == null || data.matrix[i].getType() == Material.AIR) ? ' ' : chars[i];
            if (i < 3) r1.append(ch);
            else if (i < 6) r2.append(ch);
            else r3.append(ch);
        }

        if (r1.toString().trim().isEmpty() && r2.toString().trim().isEmpty() && r3.toString().trim().isEmpty()) {
            return;
        }

        recipe.shape(r1.toString(), r2.toString(), r3.toString());
        for (int i = 0; i < 9; i++) {
            ItemStack item = data.matrix[i];
            if (item != null && item.getType() != Material.AIR) {
                recipe.setIngredient(chars[i], item.getType());
            }
        }
        try {
            Bukkit.addRecipe(recipe);
        } catch (Exception e) {
            getLogger().warning("Не удалось зарегистрировать рецепт " + data.id + ": " + e.getMessage());
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Команда доступна только игрокам.");
            return true;
        }

        if (command.getName().equalsIgnoreCase("crafts")) {
            openPlayerMenu(player);
            return true;
        }

        if (command.getName().equalsIgnoreCase("craftadmin")) {
            if (!player.hasPermission("customcrafts.admin")) {
                player.sendMessage(ChatColor.RED + "У вас нет прав.");
                return true;
            }
            if (args.length < 1) {
                player.sendMessage(ChatColor.YELLOW + "Использование: /craftadmin <id_рецепта>");
                return true;
            }
            String id = args[0].replaceAll("[^a-zA-Z0-9_]", "");
            if (id.isEmpty()) {
                player.sendMessage(ChatColor.RED + "Используйте только латиницу, цифры и _.");
                return true;
            }
            openAdminEditor(player, id);
            return true;
        }
        return false;
    }

    private void openPlayerMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54, ChatColor.DARK_PURPLE + "Кастомные крафты");
        for (CustomRecipeData data : recipes.values()) {
            ItemStack display = data.result.clone();
            ItemMeta meta = display.getItemMeta();
            if (meta != null) {
                List<String> lore = meta.hasLore() ? new ArrayList<>(Objects.requireNonNull(meta.getLore())) : new ArrayList<>();
                lore.add("");
                lore.add(ChatColor.GRAY + "ID: " + ChatColor.WHITE + data.id);
                lore.add(ChatColor.YELLOW + "Нажмите, чтобы увидеть рецепт");
                meta.setLore(lore);
                display.setItemMeta(meta);
            }
            inv.addItem(display);
        }
        player.openInventory(inv);
    }

    private void openRecipePreview(Player player, CustomRecipeData data) {
        Inventory inv = Bukkit.createInventory(null, 45, ChatColor.DARK_PURPLE + "Рецепт: " + data.id);
        ItemStack glass = createPane(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 45; i++) {
            inv.setItem(i, glass);
        }
        for (int i = 0; i < 9; i++) {
            inv.setItem(GRID_SLOTS[i], data.matrix[i]);
        }
        inv.setItem(22, createPane(Material.ARROW, ChatColor.GREEN + "Результат ➡"));
        inv.setItem(RESULT_SLOT, data.result);
        inv.setItem(BACK_SLOT, createPane(Material.BARRIER, ChatColor.RED + "Назад к списку"));
        player.openInventory(inv);
    }

    private void openAdminEditor(Player player, String id) {
        Inventory inv = Bukkit.createInventory(null, 45, ChatColor.DARK_GREEN + "Редактор: " + id);
        ItemStack glass = createPane(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 45; i++) {
            inv.setItem(i, glass);
        }
        for (int slot : GRID_SLOTS) {
            inv.setItem(slot, null);
        }
        inv.setItem(RESULT_SLOT, null);
        inv.setItem(22, createPane(Material.ARROW, ChatColor.YELLOW + "Положите результат справа ➡"));
        inv.setItem(SAVE_SLOT, createPane(Material.LIME_WOOL, ChatColor.GREEN + "Сохранить рецепт"));

        CustomRecipeData existing = recipes.get(id);
        if (existing != null) {
            for (int i = 0; i < 9; i++) {
                inv.setItem(GRID_SLOTS[i], existing.matrix[i]);
            }
            inv.setItem(RESULT_SLOT, existing.result);
        }
        player.openInventory(inv);
    }

    private ItemStack createPane(Material mat, String name) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            item.setItemMeta(meta);
        }
        return item;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        String title = e.getView().getTitle();

        if (title.equals(ChatColor.DARK_PURPLE + "Кастомные крафты")) {
            e.setCancelled(true);
            ItemStack clicked = e.getCurrentItem();
            if (clicked == null || clicked.getType() == Material.AIR) return;
            int slot = e.getRawSlot();
            if (slot >= 0 && slot < recipes.size()) {
                CustomRecipeData data = new ArrayList<>(recipes.values()).get(slot);
                openRecipePreview(player, data);
            }
            return;
        }

        if (title.startsWith(ChatColor.DARK_PURPLE + "Рецепт: ")) {
            e.setCancelled(true);
            if (e.getRawSlot() == BACK_SLOT) {
                openPlayerMenu(player);
            }
            return;
        }

        if (title.startsWith(ChatColor.DARK_GREEN + "Редактор: ")) {
            int raw = e.getRawSlot();
            if (raw < 45) {
                boolean isEditable = (raw == RESULT_SLOT);
                for (int gs : GRID_SLOTS) {
                    if (raw == gs) {
                        isEditable = true;
                        break;
                    }
                }
                if (!isEditable) {
                    e.setCancelled(true);
                    if (raw == SAVE_SLOT) {
                        String id = ChatColor.stripColor(title).replace("Редактор: ", "").trim();
                        saveRecipeFromInv(player, id, e.getView().getTopInventory());
                    }
                }
            }
        }
    }

    private void saveRecipeFromInv(Player player, String id, Inventory inv) {
        ItemStack result = inv.getItem(RESULT_SLOT);
        if (result == null || result.getType() == Material.AIR) {
            player.sendMessage(ChatColor.RED + "Положите готовый предмет в слот результата!");
            return;
        }

        ItemStack[] matrix = new ItemStack[9];
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("result", result);

        for (int i = 0; i < 9; i++) {
            ItemStack it = inv.getItem(GRID_SLOTS[i]);
            if (it != null && it.getType() != Material.AIR) {
                matrix[i] = it.clone();
                matrix[i].setAmount(1);
                cfg.set("matrix." + i, matrix[i]);
            }
        }

        File file = new File(recipesDir, id + ".yml");
        try {
            cfg.save(file);
            CustomRecipeData data = new CustomRecipeData(id, result.clone(), matrix);
            recipes.put(id, data);
            registerBukkitRecipe(data);
            player.sendMessage(ChatColor.GREEN + "Рецепт '" + id + "' успешно сохранён и зарегистрирован!");
            player.closeInventory();
        } catch (IOException ex) {
            player.sendMessage(ChatColor.RED + "Ошибка сохранения файла: " + ex.getMessage());
        }
    }

    private record CustomRecipeData(String id, ItemStack result, ItemStack[] matrix) {}
}
