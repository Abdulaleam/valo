package rainy.valo.match;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class Spawns {
    private Spawns() {}
    public static void teleportAll(MinecraftServer server, ServerWorld world, MapConfig map) {
        for (Sides side: Sides.values()) {
            List<ServerPlayerEntity> team = sortedTeam(server, side);
            MapConfig.Spawn spawn = map.spawnFor(side);
            for (int i = 0; i < team.size(); i++)
                place(world, team.get(i), spawn, i, team.size());
        }
    }
    public static void teleportOne(MinecraftServer server, ServerWorld world, MapConfig map, ServerPlayerEntity p) {
        Sides side = TeamManager.sideOf(server, p);
        if (side == null)
            return;
        List<ServerPlayerEntity> team = new ArrayList<>(TeamManager.members(server, side));
        int index = team.indexOf(p);
        if (index >= 0)
            place(world, p, map.spawnFor(side), index, team.size());
    }

    private static List<ServerPlayerEntity> sortedTeam(MinecraftServer server, Sides side) {
        List<ServerPlayerEntity> team = new ArrayList<>(TeamManager.members(server, side));
        team.sort(Comparator.comparing(ServerPlayerEntity::getNameForScoreboard));
        return team;
    }

    static int blockOffset(int block) {
        if (block == 0)
            return 0;
        return block % 2 == 1 ? (block + 1) / 2 : -(block / 2);
    }

    private static void place(ServerWorld world, ServerPlayerEntity p, MapConfig.Spawn spawn, int index, int teamSize) {
        boolean alone = index == teamSize - 1 && index % 2 == 0;
        double within = alone ? 0.0 : (index % 2 == 0 ? -0.25 : 0.25);
        double along = blockOffset(index / 2) + within;

        double x = spawn.x() + 0.5 + spawn.rightX() * along;
        double z = spawn.z() + 0.5 + spawn.rightZ() * along;
        double y = freeY(world, x, spawn.y(), z);

        p.teleport(world, x, y, z, spawn.yaw(), spawn.pitch());
        p.setVelocity(Vec3d.ZERO);
    }

    private static double freeY(ServerWorld world, double x, int y, double z) {
        BlockPos base = BlockPos.ofFloored(x, y, z);
        for (int dy = 0; dy <= 4; dy++) {
            BlockPos feet = base.up(dy);
            BlockPos head = feet.up();
            if (world.getBlockState(feet).getCollisionShape(world, feet).isEmpty()
                    && world.getBlockState(head).getCollisionShape(world, head).isEmpty()) {
                return y + dy;
            }
        }
        return y;
    }
}
