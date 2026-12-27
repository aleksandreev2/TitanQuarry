package dev.titan;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Titan.ID)
@PrefixGameTestTemplate(false)
public final class FaintTests {
    @GameTest(template="empty",batch="titan_beer",timeoutTicks=165)
    public static void wakesAndRegainsControl(GameTestHelper h) {
        var p=h.makeMockSurvivalPlayer();
        p.setPos(h.absolutePos(new BlockPos(5,3,5)).getCenter());
        var beer=new ItemStack(Titan.BEER.get());
        p.setItemInHand(InteractionHand.MAIN_HAND,beer);
        h.assertTrue(!BeerExcess.isDown(p),"Sober player fainted");
        BeerExcess.collapse(p);
        h.assertTrue(BeerExcess.elapsed(p,.25f)==.25f,"Bad initial animation clock");
        h.assertTrue(!beer.use(p.level(),p,InteractionHand.MAIN_HAND).getResult().consumesAction(),"Could drink while down");
        h.runAfterDelay(70,()->{
            h.assertTrue(BeerExcess.elapsed(p,0)==70,"Waking clock");
            var reloaded=h.makeMockSurvivalPlayer();
            reloaded.load(p.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
            h.assertTrue(BeerExcess.elapsed(reloaded,0)==70,"Lost or restarted timer on reload");
        });
        h.runAfterDelay(119,()->h.assertTrue(BeerExcess.isDown(p),"Woke too early"));
        h.runAfterDelay(120,()->{
            h.assertTrue(!BeerExcess.isDown(p) && BeerExcess.elapsed(p,0)<0,"Stuck after waking");
            h.assertTrue(beer.use(p.level(),p,InteractionHand.MAIN_HAND).getResult().consumesAction(),"Still locked");
            h.succeed();
        });
    }
}
