package rainy.valo.match;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import rainy.valo.network.MatchSyncPayload;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class HudSync {
    private static final Map<UUID, MatchSyncPayload> lastSent = new HashMap<>();

    public static void register() {
        PayloadTypeRegistry.playS2C().register(MatchSyncPayload.ID, MatchSyncPayload.CODEC);
    }
    public static void onMatchStart() {
        lastSent.clear();
    }

    public static void tick() {
        boolean clockUpdate = MatchManager.server().getTicks() % 10 == 0;
        MatchSyncPayload.Team attackers = team(Sides.ATTACKERS);
        MatchSyncPayload.Team defenders = team(Sides.DEFENDERS);
        for (ServerPlayerEntity p : MatchManager.players()) {
            MatchSyncPayload now = new MatchSyncPayload(MatchManager.phase(), MatchManager.round(),
                    Math.max(0, MatchManager.ticksLeft()), MatchManager.isClockRunning(), MatchManager.sideOf(p),
                    attackers, defenders, MatchManager.lastWinner(), MatchManager.isSuddenDeath(), MatchManager.isPractice(), false);
            MatchSyncPayload old = lastSent.get(p.getUuid());
            if (clockUpdate || old == null || !now.equals(old.withTicksLeft(now.ticksLeft()))) {
                lastSent.put(p.getUuid(), now);
                ServerPlayNetworking.send(p, now);
            }
        }
    }

    public static void onPlayerJoin(ServerPlayerEntity p) {
        lastSent.remove(p.getUuid());
    }
    public static void onMatchEnd() {
        for (ServerPlayerEntity p : MatchManager.players())
            ServerPlayNetworking.send(p, MatchSyncPayload.CLOSED);
    }
    private static MatchSyncPayload.Team team(Sides side) {
        MinecraftServer server = MatchManager.server();
        return new MatchSyncPayload.Team(MatchManager.scoreOf(side), MatchManager.alive(server, side),
                TeamManager.members(server, side).size());
    }
}
