package dev.titan;

import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.gametest.*;

@GameTestHolder(Titan.ID)
@PrefixGameTestTemplate(false)
public final class BrewTests {
    @GameTest(template="empty", batch="titan_beer")
    public static void beerRequiresWaterNotAnyPotion(GameTestHelper h) {
        var p=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());
        var table=new TransientCraftingContainer(p.inventoryMenu,3,3);
        table.setItem(0,new ItemStack(Items.WHEAT));
        table.setItem(1,new ItemStack(Items.SUGAR));
        table.setItem(2,new ItemStack(Items.WHEAT));
        table.setItem(4,PotionUtils.setPotion(new ItemStack(Items.POTION),Potions.WATER));
        var recipes=h.getLevel().getRecipeManager();
        var recipe=recipes.getRecipeFor(RecipeType.CRAFTING,table,h.getLevel()).orElse(null);
        h.assertTrue(recipe!=null && recipe.getId().equals(ResourceLocation.fromNamespaceAndPath("titan","beer")),"no beer recipe for water, wheat and sugar");
        var drink=recipe.assemble(table,h.getLevel().registryAccess());
        h.assertTrue(drink.getDescriptionId().equals("item.titan.beer") && drink.getCount()==1,"wrong drink");
        h.assertTrue(recipe.getRemainingItems(table).stream().allMatch(ItemStack::isEmpty),"bottle duplicated on craft");
        table.setItem(4,PotionUtils.setPotion(new ItemStack(Items.POTION),Potions.POISON));
        h.assertTrue(!recipe.matches(table,h.getLevel()),"beer took a poison potion");
        table.setItem(4,new ItemStack(Items.GLASS_BOTTLE));
        h.assertTrue(!recipe.matches(table,h.getLevel()),"beer made without water");
        h.succeed();
    }
}
