package me.rexsystems.rexHoppers.hopper;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;

import java.util.EnumMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/** Furnace results from the server's own recipes, so datapacks and new versions just work. */
public final class Smelter {

    public record Result(Material material, int amount) {
    }

    private final Map<Material, Result> results = new EnumMap<>(Material.class);

    public void build(Set<String> neverSmelt) {
        results.clear();
        Iterator<Recipe> iterator = Bukkit.recipeIterator();
        while (iterator.hasNext()) {
            Recipe recipe;
            try {
                recipe = iterator.next();
            } catch (Throwable ignored) {
                continue;
            }
            if (!(recipe instanceof FurnaceRecipe furnace)) {
                continue;
            }
            ItemStack result = furnace.getResult();
            if (result == null || result.getType().isAir() || result.hasItemMeta()) {
                continue;
            }
            RecipeChoice choice = furnace.getInputChoice();
            if (!(choice instanceof RecipeChoice.MaterialChoice materials)) {
                continue;
            }
            for (Material input : materials.getChoices()) {
                if (neverSmelt.contains(input.name()) || input == result.getType()) {
                    continue;
                }
                results.putIfAbsent(input, new Result(result.getType(), Math.max(1, result.getAmount())));
            }
        }
    }

    public Result result(Material input) {
        return results.get(input);
    }

    public int size() {
        return results.size();
    }
}
