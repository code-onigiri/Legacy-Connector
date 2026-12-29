package legacyconnector.v1_7_10.net.minecraftforge.oredict;

import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.inventory.InventoryCrafting;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.IRecipe;
import legacyconnector.v1_7_10.net.minecraft.world.World;

/** Shapeless counterpart of {@link ShapedOreRecipe}; translated to {@code minecraft:crafting_shapeless}. */
public class ShapelessOreRecipe implements IRecipe {
    private final ItemStack output;
    // Forge's private field, read reflectively by recipe viewers.
    private final java.util.ArrayList<Object> input = new java.util.ArrayList<>();

    public ShapelessOreRecipe(Block result, Object... recipe) {
        this(new ItemStack(result), recipe);
    }

    public ShapelessOreRecipe(Item result, Object... recipe) {
        this(new ItemStack(result), recipe);
    }

    public ShapelessOreRecipe(ItemStack result, Object... recipe) {
        this.output = result.copy();
        for (Object o : recipe) {
            if (o instanceof legacyconnector.v1_7_10.net.minecraft.block.Block b) input.add(new ItemStack(b, 1, 32767));
            else if (o instanceof Item it) input.add(new ItemStack(it, 1, 32767));
            else if (o instanceof String name) input.add(OreDictionary.getOres(name));
            else input.add(OreDictionary.mcc$ingredient(o));
        }
    }

    public java.util.ArrayList<Object> getInput() {
        return input;
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting inv) {
        return output.copy();
    }

    @Override
    public int getRecipeSize() {
        return input.size();
    }

    @Override
    public ItemStack getRecipeOutput() {
        return output;
    }

    private final java.util.Map<String, java.util.List<ItemStack>> mcc$resolved = new java.util.HashMap<>();
    private long mcc$resolvedAt = -1;

    private synchronized java.util.ArrayList<Object> mcc$required() {
        long stamp = OreDictionary.mcc$stamp();
        if (mcc$resolvedAt != stamp) {
            mcc$resolved.clear();
            mcc$resolvedAt = stamp;
        }
        java.util.ArrayList<Object> required = new java.util.ArrayList<>(input.size());
        for (Object ingredient : input) {
            String name = ingredient instanceof String s ? s : OreDictionary.oreNameOf(ingredient);
            required.add(name == null ? ingredient : mcc$resolved.computeIfAbsent(name, OreDictionary::getOres));
        }
        return required;
    }

    /** Forge's matching (see {@link ShapedOreRecipe#matches}): every non-empty slot must use up one distinct ingredient, none may be left over. */
    @Override
    public boolean matches(InventoryCrafting inv, World world) {
        java.util.ArrayList<Object> required = mcc$required();
        for (int i = 0; i < inv.getSizeInventory(); i++) {
            ItemStack slot = inv.getStackInSlot(i);
            if (slot == null) continue;
            boolean inRecipe = false;
            for (java.util.Iterator<Object> it = required.iterator(); it.hasNext();) {
                Object next = it.next();
                boolean match = false;
                if (next instanceof ItemStack want) match = OreDictionary.itemMatches(want, slot, false);
                else if (next instanceof java.util.List<?> options) {
                    for (Object o : options) {
                        if (o instanceof ItemStack item && OreDictionary.itemMatches(item, slot, false)) {
                            match = true;
                            break;
                        }
                    }
                }
                if (match) {
                    inRecipe = true;
                    it.remove();
                    break;
                }
            }
            if (!inRecipe) return false;
        }
        return required.isEmpty();
    }
}
