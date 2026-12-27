package dev.titan;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import static dev.titan.TitanSettings.Action.*;

@GameTestHolder("titan")
@PrefixGameTestTemplate(false)
public final class SettingsTests {
    @GameTest(template="empty")
    public static void disablingWearRevivesAndPreservesProgress(GameTestHelper h) {
        var p=player(h,2);
        var settings=h.getLevel().getServer().overworld().getDataStorage()
            .computeIfAbsent(TitanSettings::load,TitanSettings::new,"titan_settings");
        var r=TierTests.place(h,"quarry");
        var level=h.getLevel();
        r.restoreWear(r.tier.life);
        r.extension=Rig.DEPLOY;
        r.fuel=100;
        level.setBlockAndUpdate(r.target(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        try {
            settings.apply(p,DISABLE);
            Rig.tick(level,r.getBlockPos(),r.getBlockState(),r);
            h.assertTrue(!r.broken() && r.command(0),"disabled setting didn't allow restart");
            for(int i=0;i<Rig.CUT;i++) Rig.tick(level,r.getBlockPos(),r.getBlockState(),r);
            h.assertTrue(r.index==1 && r.wear==r.tier.life && r.fuel==50,"disabled wear should preserve damage and fuel price");
        } finally { settings.apply(p,ENABLE); }
        Rig.tick(level,r.getBlockPos(),r.getBlockState(),r);
        h.assertTrue(r.broken() && !r.running,"old wear lost on re-enable");
        h.succeed();
    }
    private static ServerPlayer player(GameTestHelper h,int permissions) {
        return new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"TitanTester")) {
            @Override protected int getPermissionLevel() { return permissions; }
        };
    }

    @GameTest(template="empty")
    public static void worldLimitIsValidatedSharedAndSaved(GameTestHelper h) {
        int old=StackRules.limit();
        try {
            var operator=player(h,2);
            var guest=player(h,0);
            var s=new TitanSettings();
            h.assertTrue(s.apply(guest,OPEN).stackSize()==64,"wrong default");
            s.setStackSize(guest,999);
            h.assertTrue(s.apply(guest,OPEN).stackSize()==64,"guest set stack size");
            s.setStackSize(operator,517);
            for(int bad:new int[]{-1,0,63,StackRules.MAX+1}) s.setStackSize(operator,bad);
            var copy=TitanSettings.load(s.save(new CompoundTag()));
            h.assertTrue(s.isDirty() && copy.apply(guest,OPEN).stackSize()==517 && StackRules.limit()==517,"setting lost");
        } finally { StackRules.update(old); }
        h.succeed();
    }

    @GameTest(template="empty")
    public static void firstVisitPerPlayer(GameTestHelper h) {
        var settings=new TitanSettings();
        var first=player(h,0);
        var welcome=settings.apply(first,JOIN);
        h.assertTrue(welcome.open() && welcome.welcome() && !welcome.editable() && !welcome.canGive(),
            "first visit should welcome a guest without granting access");
        var manual=settings.apply(first,OPEN);
        h.assertTrue(manual.open() && !manual.welcome(),"hotkey must always open regular settings");
        var interrupted=player(h,0);
        interrupted.load(first.saveWithoutId(new CompoundTag()));
        var retry=settings.apply(interrupted,JOIN);
        h.assertTrue(retry!=null && retry.welcome(),"unconfirmed welcome was lost after disconnect");
        h.assertTrue(settings.apply(interrupted,SEEN)==null,"acknowledging the welcome reopened a screen");
        var returning=player(h,0);
        returning.load(interrupted.saveWithoutId(new CompoundTag()));
        h.assertTrue(settings.apply(returning,JOIN)==null,"first visit repeated after reload");
        var reopened=settings.apply(returning,OPEN);
        h.assertTrue(reopened.open() && !reopened.welcome(),"hotkey stopped working");
        var other=settings.apply(player(h,2),JOIN);
        h.assertTrue(other.open() && other.welcome() && other.editable() && other.canGive(),
            "first player's choice affected another player");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void preTutorialVisitStillCounts(GameTestHelper h) {
        var settings=new TitanSettings();
        var existing=player(h,0);
        var data=new CompoundTag();
        data.putBoolean("titan:settings_seen",true);
        existing.getPersistentData().put(Player.PERSISTED_NBT_TAG,data);
        h.assertTrue(settings.apply(existing,JOIN)==null,"welcome repeated for an existing player");
        var manual=settings.apply(existing,OPEN);
        h.assertTrue(manual.open() && !manual.welcome(),"existing player lost direct access to settings");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void onlyWelcomeOpensTheTutorialOverTheWire(GameTestHelper h) {
        var settings=new TitanSettings();
        var operator=player(h,2);
        var guest=player(h,0);
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try {
            var join=settings.apply(guest,JOIN);
            var sync=new TitanSettings.Reply(false,true,false,TitanSettings.Notice.NONE,517);
            var denied=new TitanSettings.Reply(false,true,true,TitanSettings.Notice.CHEATS_REQUIRED,517,false,false);
            var blocked=settings.apply(guest,DISABLE);
            h.assertTrue(blocked.notice()==TitanSettings.Notice.LOCKED && blocked.wear(),"guest disabled wear");
            var admin=settings.apply(operator,DISABLE);
            h.assertTrue(admin.notice()==TitanSettings.Notice.DISABLED && !admin.wear(),"operator could not update wear");
            for(var reply:new TitanSettings.Reply[]{join,sync,denied,blocked,admin,settings.apply(operator,OPEN)}) {
                reply.encode(buf);
                var received=TitanSettings.Reply.decode(buf);
                h.assertTrue(received.equals(reply) && !buf.isReadable(),"settings message corrupted in transit");
                h.assertTrue(received.welcome()==(reply==join),"unrelated message triggered or replaced the welcome");
            }
        } finally {
            buf.release();
        }
        h.succeed();
    }

    @GameTest(template="empty")
    public static void ownerSettingsRemainEditableWithoutCreativeGrants(GameTestHelper h) {
        // GameTestServer never has a local owner. Exercise the integrated server's
        // permission inputs independently, including a privileged host with cheats off.
        var survival=new TitanSettings.Access(true,false,false,false);
        var privileged=new TitanSettings.Access(true,true,false,false);
        h.assertTrue(survival.editable() && !survival.canGive(),"survival host needs settings, not creative grants");
        h.assertTrue(privileged.editable() && !privileged.canGive(),"host bypassed disabled cheats");
        h.assertTrue(new TitanSettings.Access(true,true,true,false).canGive(),"host with world cheats was denied");
        h.assertTrue(new TitanSettings.Access(true,true,false,true).canGive(),"host with LAN cheats was denied");
        h.assertTrue(!new TitanSettings.Access(false,false,true,false).canGive(),"world cheats granted an ordinary guest");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void creativeGrantChecksPermissionsOnEveryRequest(GameTestHelper h) {
        var settings=new TitanSettings();
        var player=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"TitanOperator")) {
            int permission=2;
            @Override protected int getPermissionLevel() { return permission; }
        };
        h.assertTrue(settings.apply(player,OPEN).canGive(),"operator cannot see grant button");
        player.permission=1;
        var denied=settings.apply(player,GIVE);
        h.assertTrue(!denied.canGive() && denied.notice()==TitanSettings.Notice.LOCKED && player.getInventory().isEmpty(),
            "grant used stale permissions after demotion");
        player.permission=2;
        var granted=settings.apply(player,GIVE);
        h.assertTrue(granted.canGive() && granted.notice()==TitanSettings.Notice.GRANTED &&
            player.getInventory().countItem(Titan.CREATIVE.get())==1,"operator could not claim one quarry");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void worldWearAndGrantsRequirePermission(GameTestHelper h) {
        var settings=new TitanSettings();
        var guest=player(h,0);
        var operator=player(h,2);
        h.assertTrue(settings.apply(guest,OPEN).wear(),"wear should default to enabled");
        settings.apply(guest,DISABLE);
        h.assertTrue(settings.apply(operator,OPEN).wear(),"non-admin disabled wear");
        settings.apply(guest,GIVE);
        h.assertTrue(guest.getInventory().isEmpty(),"non-admin received a creative quarry");
        settings.apply(operator,DISABLE);
        h.assertTrue(!settings.apply(guest,OPEN).wear() && settings.isDirty(),"wear change was not shared");
        var copy=TitanSettings.load(settings.save(new CompoundTag()));
        h.assertTrue(!copy.apply(guest,OPEN).wear(),"wear reset on reload");
        copy.apply(operator,ENABLE);
        h.assertTrue(copy.apply(guest,OPEN).wear(),"operator could not re-enable wear");
        copy.apply(operator,GIVE);
        h.assertTrue(operator.getInventory().countItem(Titan.CREATIVE.get())==1,"operator gift missing");
        for (int i=0;i<36;i++) operator.getInventory().setItem(i,new ItemStack(Items.DIRT,64));
        h.assertTrue(copy.apply(operator,GIVE).notice()==TitanSettings.Notice.FULL,"full inventory reported success");
        h.assertTrue(operator.getInventory().countItem(Items.DIRT)==2304,"grant overwrote inventory");
        h.succeed();
    }
}
