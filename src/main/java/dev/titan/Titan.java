package dev.titan;

import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;

@Mod(Titan.ID)
public final class Titan {
    public static final String ID = "titan";
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, ID);

    private static RegistryObject<CoreBlock> rig(String name,RigTier tier) {
        return BLOCKS.register(name,()->new CoreBlock(tier));
    }
    private static RegistryObject<BlockItem> item(RegistryObject<CoreBlock> block) {
        return ITEMS.register(block.getId().getPath(),()->new BlockItem(block.get(),new Item.Properties().stacksTo(1)));
    }
    public static final RegistryObject<CoreBlock> SHORT=rig("mini_quarry",RigTier.MINI);
    public static final RegistryObject<CoreBlock> CORE=rig("quarry",RigTier.TITAN);
    public static final RegistryObject<CoreBlock> SUPER=rig("super_quarry",RigTier.SUPER);
    public static final RegistryObject<CoreBlock> GIANT=rig("colossus",RigTier.COLOSSUS);
    public static final RegistryObject<CoreBlock> FREE=rig("creative_quarry",RigTier.CREATIVE);
    static final RegistryObject<Block> LIGHT = BLOCKS.register("work_light", WorkLight::new);
    public static final RegistryObject<BlockItem> MINI=item(SHORT), ITEM=item(CORE), ADVANCED=item(SUPER),
        COLOSSUS=item(GIANT), CREATIVE=item(FREE);
    public static final RegistryObject<Item> HAMMER=ITEMS.register("hammer",RepairHammer::new);
    public static final RegistryObject<Item> BEER=ITEMS.register("beer",BeerItem::new);
    public static final RegistryObject<Item> GUIDE=ITEMS.register("field_guide",FieldGuide::new);
    public static final RegistryObject<Item> TABLET=ITEMS.register("tablet",TabletItem::new);
    public static final RegistryObject<BlockEntityType<Rig>> RIG = ENTITIES.register("quarry",
        () -> BlockEntityType.Builder.of(Rig::new, SHORT.get(), CORE.get(), SUPER.get(), GIANT.get(), FREE.get()).build(null));
    public static final RegistryObject<MenuType<Panel>> PANEL = MENUS.register("quarry",
        () -> IForgeMenuType.create(Panel::new));

    public Titan() {
        TitanSettings.register();
        TabletLink.register();
        ModEffects.register();
        BeerExcess.register();
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        Upgrade.register(ITEMS);
        IndustrySounds.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        bus.addListener(this::addItem);
    }

    private void addItem(BuildCreativeModeTabContentsEvent event) {
        if(event.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES) event.accept(GUIDE.get());
        if(event.getTabKey()==CreativeModeTabs.FOOD_AND_DRINKS) event.accept(BEER.get());
        if (event.getTabKey()==CreativeModeTabs.REDSTONE_BLOCKS) {
            event.accept(MINI.get());
            event.accept(ITEM.get());
            event.accept(ADVANCED.get());
            event.accept(COLOSSUS.get());
            event.accept(HAMMER.get());
            event.accept(TABLET.get());
            for(var kind:Upgrade.values()) event.accept(kind.stack());
        }
    }
}
