package net.radiant.benchmark;

import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import net.minecraft.world.GameRules;
import net.minecraft.world.WorldServer;

final class BenchmarkWorld {
    static final long SEED = 681889L;
    static final int LAYOUT_VERSION = 1;
    static final int FLOOR_Y = 192;
    static final int VIEW_DISTANCE_CHUNKS = 8;
    static final BlockPos CAMERA_FLOOR = new BlockPos(-1, FLOOR_Y, 0);

    private BenchmarkWorld() {
    }

    static void build(WorldServer world) {
        GameRules rules = world.getGameRules();
        rules.setOrCreateGameRule("doDaylightCycle", "false");
        rules.setOrCreateGameRule("doMobSpawning", "false");
        rules.setOrCreateGameRule("randomTickSpeed", "0");
        world.setWorldTime(6000);
        world.getWorldInfo().setRaining(false);
        world.getWorldInfo().setThundering(false);
        world.getWorldInfo().setCleanWeatherTime(Integer.MAX_VALUE);

        for (int x = -16; x <= 16; x++) {
            for (int z = -3; z <= 34; z++) {
                world.setBlockState(new BlockPos(x, FLOOR_Y, z), Blocks.STONEBRICK.getDefaultState(), 2);
            }
        }
    }
}
