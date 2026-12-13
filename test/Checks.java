package local.leadreturn.test;

import com.mojang.authlib.GameProfile;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.phys.Vec3;

// Separate test-only Fabric jar. Never starts a listening network server.
public final class Checks implements PreLaunchEntrypoint {
    public void onPreLaunch() {
        try {
            SharedConstants.tryDetectVersion();
            Bootstrap.bootStrap();
            var access = LevelStorageSource.createDefault(Path.of("saves")).createAccess("fixture");
            try (var server = GameTestServer.create(Thread.currentThread(), access,
                    ServerPacksSource.createPackRepository(access), Optional.empty(), false, 1)) {
                var init = GameTestServer.class.getDeclaredMethod("initServer");
                init.setAccessible(true);
                if (!Boolean.TRUE.equals(init.invoke(server))) throw new AssertionError("setup");
                run(server.overworld());
            }
            System.out.println("LEAD RETURN: ALL CHECKS PASSED");
            System.exit(0);
        } catch (Throwable ex) {
            ex.printStackTrace();
            System.exit(1);
        }
    }

    private static class FixturePlayer extends ServerPlayer {
        GameType mode = GameType.SURVIVAL;
        boolean online = true;
        FixturePlayer(ServerLevel level, String name) {
            super(level.getServer(), level, new GameProfile(UUID.randomUUID(), name), ClientInformation.createDefault());
            var socket = new net.minecraft.network.Connection(PacketFlow.SERVERBOUND);
            connection = new ServerGamePacketListenerImpl(level.getServer(), socket, this,
                    CommonListenerCookie.createInitial(getGameProfile(), false)) {
                public boolean isAcceptingMessages() { return online; }
            };
            setPos(0, 70, 0);
            getAbilities().instabuild = false;
        }
        public GameType gameMode() { return mode == null ? GameType.SURVIVAL : mode; }
    }

    private static void expect(String label, boolean ok) {
        if (!ok) throw new AssertionError(label);
        System.out.println("PASS: " + label);
    }

    private static int drops(ServerLevel level) {
        int leads = 0;
        for (var e : level.getAllEntities()) {
            if (e instanceof ItemEntity i && i.getItem().is(Items.LEAD)) leads += i.getItem().getCount();
        }
        return leads;
    }

    private static void run(ServerLevel level) {
        // GameTestServer is initialized directly without its normal tick loop.
        // Pump the main server executor as well as chunk tasks during warm-up.
        var chunk = new net.minecraft.world.level.ChunkPos(0, 0);
        long deadline = System.nanoTime() + 45_000_000_000L;
        var loaded = level.getChunkSource().addTicketAndLoadWithRadius(
                net.minecraft.server.level.TicketType.FORCED, chunk, 2);
        level.getServer().managedBlock(() -> loaded.isDone() || System.nanoTime() >= deadline);
        if (!loaded.isDone()) throw new AssertionError("chunk ticket timed out");
        loaded.join();
        while (!level.areEntitiesActuallyLoadedAndTicking(chunk)) {
            if (System.nanoTime() > deadline) throw new AssertionError("test chunk failed to load");
            long until = System.nanoTime() + 2_000_000L;
            level.getServer().managedBlock(() -> System.nanoTime() >= until);
            level.tick(() -> true);
        }
        var holder = new FixturePlayer(level, "Holder");
        var other = new FixturePlayer(level, "Other");
        var inv = holder.getInventory();
        var cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
        cow.setPos(1, 70, 1);
        expect("cow tracked in test world", level.addFreshEntity(cow) && level.getEntity(cow.getUUID()) == cow);
        inv.setItem(0, new ItemStack(Items.LEAD));
        cow.interact(holder, InteractionHand.MAIN_HAND, Vec3.ZERO);
        expect("attach consumes one", cow.getLeashHolder() == holder && inv.countItem(Items.LEAD) == 0);
        cow.interact(holder, InteractionHand.MAIN_HAND, Vec3.ZERO);
        if (Boolean.getBoolean("test.baseline")) {
            expect("without mod, release: inventory 0, ground 1", !cow.isLeashed()
                    && inv.countItem(Items.LEAD) == 0 && drops(level) == 1);
            cow.setLeashedTo(holder, true);
            holder.setPos(50, 70, 0);
            Leashable.tickLeash(level, cow);
            expect("without mod, snap: inventory 0, one more on ground", !cow.isLeashed()
                    && inv.countItem(Items.LEAD) == 0 && drops(level) == 2);
            return;
        }
        expect("release: inventory 1, ground 0", !cow.isLeashed() && inv.countItem(Items.LEAD) == 1 && drops(level) == 0);
        cow.dropLeash();
        expect("repeat detach cannot duplicate", inv.countItem(Items.LEAD) == 1 && drops(level) == 0);
        cow.setLeashedTo(holder, true);
        holder.setPos(50, 70, 0);
        Leashable.tickLeash(level, cow);
        expect("distance snap stacks exactly one", !cow.isLeashed() && inv.countItem(Items.LEAD) == 2 && drops(level) == 0);
        holder.setPos(0, 70, 0);
        cow.setLeashedTo(holder, true);
        cow.dropAllLeashConnections(other);
        expect("another player cutting does not take the lead", inv.countItem(Items.LEAD) == 3
                && other.getInventory().countItem(Items.LEAD) == 0 && drops(level) == 0);
        cow.setLeashedTo(holder, true);
        cow.removeLeash();
        expect("no-drop path stays empty", inv.countItem(Items.LEAD) == 3 && drops(level) == 0);
        cow.setLeashedTo(holder, true);
        cow.setLeashedTo(other, true);
        expect("transfer returns nothing", inv.countItem(Items.LEAD) == 3
                && other.getInventory().countItem(Items.LEAD) == 0 && drops(level) == 0);
        cow.dropLeash();
        expect("only the current holder receives the lead", inv.countItem(Items.LEAD) == 3
                && other.getInventory().countItem(Items.LEAD) == 1 && drops(level) == 0);
        for (int i = 0; i < 36; i++) inv.setItem(i, new ItemStack(Items.STONE, 64));
        cow.setLeashedTo(holder, true);
        holder.setPos(50, 70, 0);
        Leashable.tickLeash(level, cow);
        expect("full inventory snap: ground 1", inv.countItem(Items.LEAD) == 0 && drops(level) == 1);
        holder.setPos(0, 70, 0);
        inv.setItem(10, new ItemStack(Items.LEAD, 63));
        cow.setLeashedTo(holder, true);
        cow.dropLeash();
        expect("last stack space used", inv.countItem(Items.LEAD) == 64 && drops(level) == 1);
        inv.clearContent();
        cow.setLeashedTo(new LeashFenceKnotEntity(level, new BlockPos(2,70,2)), true);
        cow.dropLeash();
        expect("knot: vanilla drop", drops(level) == 2 && inv.countItem(Items.LEAD) == 0);
        cow.setLeashedTo(EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND), true);
        cow.dropLeash();
        expect("mob holder: vanilla drop", drops(level) == 3 && inv.countItem(Items.LEAD) == 0);
        holder.online = false;
        cow.setLeashedTo(holder, true);
        cow.dropLeash();
        expect("inactive connection: vanilla drop", drops(level) == 4 && inv.countItem(Items.LEAD) == 0);
        holder.online = true;
        holder.mode = GameType.CREATIVE;
        holder.getAbilities().instabuild = true;
        cow.setLeashedTo(holder, true);
        cow.interact(holder, InteractionHand.MAIN_HAND, Vec3.ZERO);
        expect("creative release: no lead created", drops(level) == 4 && inv.countItem(Items.LEAD) == 0 && !cow.isLeashed());
        holder.mode = GameType.SPECTATOR;
        holder.getAbilities().instabuild = false;
        cow.setLeashedTo(holder, true);
        cow.dropLeash();
        expect("spectator: vanilla drop", drops(level) == 5 && inv.countItem(Items.LEAD) == 0);
        holder.mode = GameType.SURVIVAL;
        cow.setLeashedTo(holder, true);
        holder.setHealth(0);
        cow.dropLeash();
        expect("dead holder: vanilla drop", drops(level) == 6 && inv.countItem(Items.LEAD) == 0);
    }
}
