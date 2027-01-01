package net.radiant.benchmark;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.player.EntityPlayerMP;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.impl.play.server.*;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.init.Items;
import net.minecraft.util.BlockPos;
import net.minecraft.init.Blocks;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

final class BenchmarkSuite {
    private static final Logger LOGGER = LoggerFactory.getLogger(BenchmarkSuite.class);
    private static final long PREPARATION_TIMEOUT = TimeUnit.SECONDS.toNanos(90);
    private static final double X = -0.5;
    private static final double Y = BenchmarkWorld.FLOOR_Y + 1;
    private static final double Z = 0.5;
    private static final float YAW = 0;
    private static final float SELECTED_PITCH = 0;
    private static final String[] POSES = {"remote-first-person", "local-rear-f5", "local-front-f5"};

    private final IntegratedServer server;
    private final boolean exitAfterSuite;
    private final GameSettings.Perspective originalPerspective;
    private final boolean originalHideGui;
    private final boolean originalPlayers;
    private final boolean originalViewBobbing;
    private final boolean originalPauseOnLostFocus;
    private final int width;
    private final int height;
    private final int seconds = Math.clamp(Integer.getInteger("radiant.benchmark.seconds", 10), 1, 180);
    private final int warmup = Math.clamp(Integer.getInteger("radiant.benchmark.warmup", 3), 0, 120);
    private final JsonArray reports = new JsonArray();
    private final JsonObject report = new JsonObject();

    private volatile EntityPlayerMP fakePlayer;
    private EntityOtherPlayerMP remote;
    private int tick;
    private WorldClient world;
    private ListenableFuture<?> pending;
    private int phaseIndex;
    private Stage stage = Stage.JOINING;
    private long stageStarted = System.nanoTime();

    private BenchmarkSuite(Minecraft mc, String folder, boolean exitAfterSuite) {
        server = mc.getIntegratedServer();
        this.exitAfterSuite = exitAfterSuite;
        originalPerspective = mc.gameSettings.thirdPersonView;
        originalHideGui = mc.gameSettings.hideGUI;
        originalPlayers = mc.getRenderManager().isDebugBoundingBox();
        originalViewBobbing = mc.gameSettings.viewBobbing;
        originalPauseOnLostFocus = mc.gameSettings.pauseOnLostFocus;
        mc.gameSettings.pauseOnLostFocus = false;
        width = mc.displayWidth;
        height = mc.displayHeight;
        report.addProperty("schemaVersion", 1);
        report.addProperty("suite", "entity-players");
        report.addProperty("worldFolder", folder);
        report.addProperty("worldSeed", BenchmarkWorld.SEED);
        report.addProperty("layoutVersion", BenchmarkWorld.LAYOUT_VERSION);
        report.add("phases", reports);
    }

    static BenchmarkSuite launch(Minecraft mc, boolean exitAfterSuite) {
        String folder = "benchmark-" + UUID.randomUUID();
        WorldSettings settings = new WorldSettings(
                BenchmarkWorld.SEED, WorldSettings.GameType.CREATIVE, false, false, WorldType.DEFAULT);
        mc.gameSettings.renderDistanceChunks = BenchmarkWorld.VIEW_DISTANCE_CHUNKS;
        mc.launchIntegratedServer(folder, "Radiant Players Benchmark", settings);
        LOGGER.info("Preparing benchmark world {}", folder);
        return new BenchmarkSuite(mc, folder, exitAfterSuite);
    }

    void endFrame(Minecraft mc, long frameStart) {
        long now = System.nanoTime();
        if (mc.getIntegratedServer() != server || (world != null && (mc.world != world || mc.player == null))) {
            ClientBenchmark.stopSuite(mc, "world changed");
            return;
        }
        if (mc.displayWidth != width || mc.displayHeight != height || (world != null && mc.currentScreen != null)) {
            ClientBenchmark.stopSuite(mc, "window size or screen changed");
            return;
        }
        if (pending != null && pending.isDone()) {
            try {
                Futures.getDone(pending);
                pending = null;
            } catch (ExecutionException | CancellationException e) {
                LOGGER.warn("Players fixture server task failed", e);
                ClientBenchmark.stopSuite(mc, "server task failed");
                return;
            }
        }
        if ((stage == Stage.JOINING || stage == Stage.TRAVELLING) && now - stageStarted >= PREPARATION_TIMEOUT) {
            ClientBenchmark.stopSuite(mc, "timed out during " + stage);
            return;
        }

        switch (stage) {
            case JOINING -> {
                if (mc.world != null && mc.player != null && mc.currentScreen == null) {
                    world = mc.world;
                    mc.gameSettings.thirdPersonView = GameSettings.Perspective.FIRST_PERSON;
                    mc.gameSettings.hideGUI = true;
                    mc.gameSettings.viewBobbing = false;
                    String playerName = mc.player.getName();
                    pending = server.addScheduledTask(() -> {
                        BenchmarkWorld.build(server.worldServerForDimension(0));
                        EntityPlayerMP player = server.getConfigurationManager().getPlayerByUsername(playerName);
                        if (player == null) {
                            throw new IllegalStateException("Players fixture player disconnected");
                        }
                        player.capabilities.isFlying = true;
                        player.sendPlayerAbilities();
                        player.playerNetServerHandler.setPlayerLocation(X, Y, Z, YAW, SELECTED_PITCH);
                        equip(player, false);
                        var worldServer = server.worldServerForDimension(0);
                        var manager = new ItemInWorldManager(worldServer);

                        var other = new EntityPlayerMP(server, worldServer,
                                new GameProfile(new UUID(0, 2), "ParityGuest"), manager);
                        other.setPositionAndRotation(0.75, Y, 3.5, 170, 0);
                        other.setRotationYawHead(170);
                        equip(other, true);
                        sendFakePlayer(player, other);
                        fakePlayer = other;
                    });
                    enter(Stage.TRAVELLING, now);
                }
            }
            case TRAVELLING -> {
                if (pending == null && atDestination(mc)
                        && fakePlayer != null && world.getEntityByID(fakePlayer.getEntityId()) instanceof EntityOtherPlayerMP guest
                        && world.getBlockState(BenchmarkWorld.CAMERA_FLOOR).getBlock() == Blocks.STONEBRICK) {
                    remote = guest;
                    var board = world.getScoreboard();
                    board.createTeam("parity");
                    board.addPlayerToTeam(remote.getName(), "parity");
                    startPose(mc, now);
                }
            }
            case WARMING_UP -> {
                mc.renderGlobal.setDisplayListEntitiesDirty();
                if (now - stageStarted >= TimeUnit.SECONDS.toNanos(warmup) && validateTarget(mc, true)) {
                    ClientBenchmark.beginPhase(mc, phase(), seconds, warmup);
                    enter(Stage.CAPTURING, now);
                }
            }
            case CAPTURING -> {
                if (!validateTarget(mc, false)) {
                    return;
                }
                JsonObject result = ClientBenchmark.sample(frameStart, now);
                if (result != null) {
                    reports.add(result);
                    LOGGER.info("Players fixture captured phase={}", phase());
                    if (phaseIndex + 1 < POSES.length) {
                        ++phaseIndex;
                        startPose(mc, now);
                    } else {
                        ClientBenchmark.stopSuite(mc, "complete");
                    }
                }
            }
        }
    }

    private boolean validateTarget(Minecraft mc, boolean logMatch) {
        boolean matches = atDestination(mc) && world.getEntityByID(fakePlayer.getEntityId()) == remote
                && remote.getHeldItem() != null && remote.getCurrentArmor(3) != null
                && mc.player.getHeldItem() != null && mc.player.getCurrentArmor(3) != null;
        if (logMatch && matches) {
            LOGGER.info("Players measuring phase={} remote={} type={} skin={} local={} type={} skin={}",
                    phase(), remote.getName(), remote.getSkinType(), remote.getLocationSkin(),
                    mc.player.getName(), mc.player.getSkinType(), mc.player.getLocationSkin());
        }
        if (!matches) ClientBenchmark.stopSuite(mc, "Players or camera missing");
        return matches;
    }

    private static void equip(EntityPlayerMP player, boolean remote) {
        ItemStack held = new ItemStack(remote ? Items.DIAMOND_SWORD : Items.IRON_SWORD);
        if (!"1".equals(System.getenv("RADIANT_PARITY_PLAIN_PLAYER_ITEMS"))) {
            held.addEnchantment(Enchantment.SHARPNESS, 1);
        }
        player.inventory.mainInventory[player.inventory.currentItem] = held;
        player.inventory.armorInventory[3] = new ItemStack(remote ? Items.GOLDEN_HELMET : Items.DIAMOND_HELMET);
        player.inventory.armorInventory[0] = new ItemStack(remote ? Items.IRON_BOOTS : Items.GOLDEN_BOOTS);
        if (!remote) player.inventoryContainer.detectAndSendChanges();
    }

    private static void sendFakePlayer(EntityPlayerMP recipient, EntityPlayerMP other) {
        var packets = recipient.playerNetServerHandler;
        packets.sendPacket(new S38PacketPlayerListItem(S38PacketPlayerListItem.Action.ADD_PLAYER, other));
        packets.sendPacket(new S0CPacketSpawnPlayer(other));
        packets.sendPacket(new S19PacketEntityHeadLook(other, (byte) 120));
        packets.sendPacket(new S04PacketEntityEquipment(other.getEntityId(), 0, other.getHeldItem()));
        for (int slot = 1; slot <= 4; slot++) {
            packets.sendPacket(new S04PacketEntityEquipment(other.getEntityId(), slot, other.getCurrentArmor(slot - 1)));
        }
    }

    private String phase() {
        return POSES[phaseIndex];
    }

    private void startPose(Minecraft mc, long now) {
        mc.gameSettings.thirdPersonView = GameSettings.Perspective.values()[phaseIndex];
        LOGGER.info("Players fixture phase={}", phase());
        enter(Stage.WARMING_UP, now);
    }

    private void enter(Stage next, long now) {
        stage = next;
        stageStarted = now;
    }

    private static boolean atDestination(Minecraft mc) {
        return mc.player.getDistanceSq(X, Y, Z) < 0.01;
    }

    void beforeRender(Minecraft mc) {
        if ((stage == Stage.WARMING_UP || stage == Stage.CAPTURING) && mc.player != null) {
            mc.player.rotationYaw = YAW;
            mc.player.prevRotationYaw = YAW;
            mc.player.rotationPitch = SELECTED_PITCH;
            mc.player.prevRotationPitch = SELECTED_PITCH;
        }
    }

    void tick(Minecraft mc) {
        if (remote == null || ++tick % 9 != 0) return;
        mc.player.swingItem();
        int animationTick = tick;
        String recipientName = mc.player.getName();
        server.addScheduledTask(() -> {
            EntityPlayerMP recipient = server.getConfigurationManager().getPlayerByUsername(recipientName);
            if (recipient == null) return;
            var packets = recipient.playerNetServerHandler;
            fakePlayer.setPositionAndRotation(animationTick % 18 == 0 ? 1.2 : 0.7, Y, 3.5, 170, 0);
            packets.sendPacket(new S18PacketEntityTeleport(fakePlayer));
            packets.sendPacket(new S0BPacketAnimation(fakePlayer, 0));
        });
    }

    void finish(Minecraft mc, String reason) {
        if (pending != null) {
            pending.cancel(false);
        }
        mc.gameSettings.thirdPersonView = originalPerspective;
        mc.gameSettings.hideGUI = originalHideGui;
        mc.getRenderManager().setDebugBoundingBox(originalPlayers);
        mc.gameSettings.viewBobbing = originalViewBobbing;
        mc.gameSettings.pauseOnLostFocus = originalPauseOnLostFocus;
        report.addProperty("complete", reports.size() == POSES.length);
        report.addProperty("endReason", reason);
        ClientBenchmark.writeReport(report, "suite-");
        if (exitAfterSuite) {
            mc.shutdown();
        }
    }

    private enum Stage {
        JOINING, TRAVELLING, WARMING_UP, CAPTURING
    }
}
