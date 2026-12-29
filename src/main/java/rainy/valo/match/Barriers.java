package rainy.valo.match;

import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;


public final class Barriers {
    private static final Logger LOGGER = LoggerFactory.getLogger("valo");

    private Barriers() {}

    public static void place(MinecraftServer server, ServerWorld world, MapConfig map) {
        clear(server);
        List<Long> placed = new ArrayList<>();
        for (MapConfig.Region r : map.barriers()) {
            for (int x = r.minX(); x <= r.maxX(); x++) {
                for (int y = r.minY(); y <= r.maxY(); y++) {
                    for (int z = r.minZ(); z <= r.maxZ(); z++) {
                        BlockPos pos = new BlockPos(x, y, z);
                        if (world.getBlockState(pos).isAir()) {
                            world.setBlockState(pos, Blocks.BARRIER.getDefaultState());
                            placed.add(pos.asLong());
                        }
                    }
                }
            }
        }
        long[] array = new long[placed.size()];
        for (int i = 0; i < array.length; i++) array[i] = placed.get(i);
        BarrierStorage.get(server).set(world.getRegistryKey().getValue().toString(), array);
        flush(server);
    }

    public static void clear(MinecraftServer server) {
        BarrierStorage storage = BarrierStorage.get(server);
        long[] positions = storage.positions();
        if (positions.length == 0) {
            storage.clear();
            return;
        }
        Identifier id = Identifier.tryParse(storage.dimension());
        ServerWorld world = id == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, id));
        int removed = 0;
        if (world != null) {
            for (long packed : positions) {
                BlockPos pos = BlockPos.fromLong(packed);
                if (world.getBlockState(pos).isOf(Blocks.BARRIER)) {
                    world.setBlockState(pos, Blocks.AIR.getDefaultState());
                    removed++;
                }
            }
        }
        storage.clear();
        flush(server);
        if (removed > 0)
            LOGGER.info("Removed {} match barrier blocks", removed);
    }

    private static void flush(MinecraftServer server) {
        server.getOverworld().getPersistentStateManager().save();
    }

    public static void restoreLeftovers(MinecraftServer server) {
        clear(server);
    }
}
