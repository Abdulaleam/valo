package rainy.valo.match;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.datafixers.kinds.IdF;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.World;
import rainy.valo.Agents.AgentManager;
import rainy.valo.Entity.LeerEntity;
import rainy.valo.Entity.SoulOrbEntity;
import rainy.valo.network.SpectateCyclePayload;

import java.util.*;

public final class MatchManager {
    public static final int AGENT_SELECT_TICKS = 80 * 20;
    public static final int BUY_TICKS = 30 * 20;
    public static final int BUY_FIRST_TICKS = 45 * 20;
    public static final int LIVE_TICKS = 100 * 20;
    public static final int POST_ROUND_TICKS = 7 * 20;
    public static final int HALF_ROUNDS = 12;
    public static final int ROUNDS_TO_WIN = 13;

    private record Saved(GameMode mode, RegistryKey<World> world, double x, double y, double z, float yaw, float pitch) {
    }

    private static MatchPhase phase = MatchPhase.IDLE;
    private static ServerWorld world;
    private static int ticksLeft;
    private static int round;
    private static boolean practice;
    private static final int[] score = new int[2];
    private static boolean switched;
    private static Sides lastWinner;
    private static final Map<UUID, Saved> saved = new HashMap<>();
    private static final Set<UUID> dead = new HashSet<>();
    private static Map<UUID, UUID> spectating = new HashMap<>();
    private static final Map<UUID, ServerPlayerEntity> players = new LinkedHashMap<>();

    private MatchManager() {

    }
    public static boolean isRunning() {
        return phase != MatchPhase.IDLE;
    }

    public static MatchPhase phase() {
        return phase;
    }

    public static int round() {
        return round;
    }

    public static boolean contains(ServerPlayerEntity p) {
        return isRunning() && players.get(p.getUuid()) == p;
    }

    public static Collection<ServerPlayerEntity> players() {
        return players.values();
    }

    public static boolean isAlive(ServerPlayerEntity p) {
        return contains(p) && p.isAlive() && !p.isSpectator() && !dead.contains(p.getUuid());
    }

    public static Sides sideOf(ServerPlayerEntity p) {
        return TeamManager.sideOf(server(), p);
    }

    public static MinecraftServer server() {
        return world.getServer();
    }

    public static boolean isPhase(MatchPhase wanted) {
        return phase == wanted;
    }
    public static boolean isPractice() {
        return  practice;
    }

    public static int ticksLeft() {
        return ticksLeft;
    }

    public static Sides lastWinner() {
        return lastWinner;
    }

    public static boolean abilitiesAllowed(ServerPlayerEntity p) {
        return !contains(p) || phase == MatchPhase.LIVE || phase == MatchPhase.POST_ROUND;
    }

    public static int scoreOf(Sides side) {
        return score[groupOf(side)];
    }
    private static int groupOf(Sides side) {
        return (side == Sides.ATTACKERS) != switched ? 0 : 1;
    }

    public static boolean isSuddenDeath() {
        return score[0] == ROUNDS_TO_WIN - 1 && score[1] == ROUNDS_TO_WIN - 1;
    }

    private static String scoreLine() {
        return "Attackers " + scoreOf(Sides.ATTACKERS) + " : " + scoreOf(Sides.DEFENDERS) + " Defenders";
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(MatchManager::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> onJoin(handler.getPlayer(), server));
        ServerLifecycleEvents.SERVER_STARTED.register(Barriers::restoreLeftovers);
        ServerLifecycleEvents.SERVER_STOPPING.register(MatchManager::end);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(MatchManager::allowDamage);
        ServerLivingEntityEvents.ALLOW_DEATH.register(MatchManager::allowDeath);
        PayloadTypeRegistry.playC2S().register(SpectateCyclePayload.ID, SpectateCyclePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SpectateCyclePayload.ID,
                (payload, context) -> cycleSpectator(context.player()));
    }

    public static void registerCommands(CommandDispatcher<ServerCommandSource> d) {
        d.register(CommandManager.literal("valorant")
                .then(CommandManager.literal("start")
                        .requires(src -> src.hasPermissionLevel(2))
                .executes(ctx -> start(ctx.getSource()))));

        d.register(CommandManager.literal("valorant")
                .then(CommandManager.literal("end")
                        .requires(src -> src.hasPermissionLevel(2))
                        .executes(ctx -> {
                            if (!isRunning()) {
                                ctx.getSource().sendError(Text.literal("No match is Running"));
                                return 0;
                            }
                            end(ctx.getSource().getServer());
                            ctx.getSource().sendFeedback(() -> Text.literal("Match ended. Teams are kept and open."), true);
                            return 1;
                        }))
                        .then(CommandManager.literal("reset")
                                .requires(src -> src.hasPermissionLevel(2))
                                .executes(ctx -> {
                                    end(ctx.getSource().getServer());
                                    TeamTools.clearAll(ctx.getSource().getServer());
                                    ctx.getSource().sendFeedback(() -> Text.literal("Match stopped and both teams cleared."), true);
                                    return 1;
                                }))
                .then(CommandManager.literal("debug")
                        .requires(src -> src.hasPermissionLevel(2))
                        .then(CommandManager.literal("score")
                                .then(CommandManager.argument("attackers", IntegerArgumentType.integer(0, 12))
                                        .then(CommandManager.argument("defenders", IntegerArgumentType.integer(0, 12)).executes(ctx -> {
                                            score[groupOf(Sides.ATTACKERS)] = IntegerArgumentType.getInteger(ctx, "attackers");
                                            score[groupOf(Sides.DEFENDERS)] = IntegerArgumentType.getInteger(ctx, "defenders");
                                            ctx.getSource().sendFeedback(() -> Text.literal(scoreLine()), true);
                                            return 1;
                                        }))))
                        .then(CommandManager.literal("skip").executes(ctx -> {
                            if (!skip (ctx.getSource().getServer())) {
                                ctx.getSource().sendError(Text.literal("No Match is Running"));
                                return 0;
                            }
                            return 1;
                        }))));

    }

    private static int start(ServerCommandSource src) {
        MinecraftServer server = src.getServer();
        if (phase == MatchPhase.MATCH_OVER)
            end(server);
        if (isRunning()) {
            src.sendError(Text.literal("A match is running already. do ( /valorant end ) to stop it"));
            return 0;
        }
        List<ServerPlayerEntity> roster = new ArrayList<>();
        for (Sides s : Sides.values()) {
            TeamManager.team(server, s);
            roster.addAll(TeamManager.members(server, s));
        }

        if (roster.isEmpty()) {
            src.sendError(Text.literal("Nobody is on a team. use /valorant team join first"));
            return 0;
        }

        world = src.getWorld();
        for (ServerPlayerEntity p : roster)
            enter(p);

        MapConfig.Spawn probe = Maps.current().attackers();
        if (world.getBlockState(new BlockPos(probe.x(), probe.y() - 1, probe.z())).isAir()) {
            src.sendFeedback(() -> Text.literal("nothing is here. is this " + Maps.current().name() + " world").formatted(Formatting.YELLOW), false);
        }
        if (!server.isPvpEnabled())
            src.sendFeedback(() -> Text.literal("PVP is off in the server properties, you cant dmg anyway brh, go fix it my mod is perfectly fine its your fault ganng").formatted(Formatting.YELLOW), false);
        if (world.getDifficulty() == Difficulty.PEACEFUL)
        src.sendFeedback(() -> Text.literal("do you never learn peaceful will heal everyone and no one will die that breaks the idea of the mod you can do like i did and disable mob spawning").formatted(Formatting.YELLOW), false);

        round = 0;
        practice = false;
        switched = false;
        score[0] = 0;
        score[1] = 0;
        lastWinner = null;
        phase = MatchPhase.AGENT_SELECT;
        ticksLeft = AGENT_SELECT_TICKS;
        HudSync.onMatchStart();
        announce(server, Text.literal("Match starting: agent select (80s). Pick with /valorant agent <name>")
                .formatted(Formatting.AQUA));
        src.sendFeedback(() -> Text.literal("Match started with " + roster.size() + " player(s)."), true);
        return 1;
    }

    public static void end(MinecraftServer server) {
        if (!isRunning())
            return;
        dropLeavers(server);
        HudSync.onMatchEnd();
        discardValoEntities();
        phase = MatchPhase.IDLE;
        for (ServerPlayerEntity p : players.values())
            restore(p);
        players().clear();
        Barriers.clear(server);
        dead.clear();
        spectating.clear();
        world = null;
    }

    public static boolean skip(MinecraftServer server) {
        if (!isRunning())
            return false;
        advance(server);
        return true;
    }

    private static void enter(ServerPlayerEntity p) {
        saved.putIfAbsent(p.getUuid(), new Saved(p.interactionManager.getGameMode(), p.getServerWorld().getRegistryKey(),
                p.getX(), p.getY(), p.getZ(), p.getYaw(), p.getPitch()));
        p.changeGameMode(GameMode.ADVENTURE);
        players.put(p.getUuid(), p);
    }

    private static void restore(ServerPlayerEntity p) {
        Saved s = saved.remove(p.getUuid());
        if (s == null)
            return;
        p.setCameraEntity(p);
        p.changeGameMode(s.mode());
        ServerWorld w = p.getServer().getWorld(s.world());
        if (w != null)
            p.teleport(w, s.x(), s.y(), s.z(), s.yaw(), s.pitch());
    }

    private static void onJoin(ServerPlayerEntity p, MinecraftServer server) {
        if (!isRunning() || TeamManager.sideOf(server, p) == null) {
            restore(p);
            return;
        }
        if (players.containsKey(p.getUuid()))
            leave(players.get(p.getUuid()));
        enter(p);
        if (phase == MatchPhase.BUY) {
            dead.remove(p.getUuid());
            Spawns.teleportOne(server, world, Maps.current(), p);
        }
        if (phase == MatchPhase.LIVE || phase == MatchPhase.POST_ROUND)
            markDead(p);
        if (phase == MatchPhase.MATCH_OVER)
            p.changeGameMode(GameMode.SPECTATOR);
        HudSync.onPlayerJoin(p);
    }

    private static void dropLeavers(MinecraftServer server) {
        for (ServerPlayerEntity p : new ArrayList<>(players.values())) {
            if (server.getPlayerManager().getPlayer(p.getUuid()) != p)
                leave(p);
        }
    }
    private static void leave(ServerPlayerEntity p) {
        players.remove(p.getUuid());
        spectating.remove(p.getUuid());
    }

    private static void onDisconnect(ServerPlayerEntity p) {
        if (isRunning())
            restore(p);
    }
    private static void tick(MinecraftServer server) {
        if (!isRunning())
            return;

        dropLeavers(server);
        for (ServerPlayerEntity p : players.values()) {
            p.getHungerManager().setFoodLevel(17);
            p.getHungerManager().setSaturationLevel(0);
        }
        for (UUID id : new ArrayList<>(dead)) {
            ServerPlayerEntity d = server.getPlayerManager().getPlayer(id);
            if (d != null)
                updateSpectator(server, d);
        }
        if (phase == MatchPhase.BUY)
            practice = !bothSidesPresent(server);
        if (phase == MatchPhase.LIVE && practice && bothSidesPresent(server))
            endRound(server, null, "your friend is back the round is gonna start");
        if (phase == MatchPhase.LIVE && !practice)
            checkElimination(server);
        HudSync.tick();
        if (isClockRunning() && --ticksLeft <= 0)
            advance(server);

        if (server.getTicks() % 20 == 0)
            showTimer(server);
    }

    public static boolean isClockRunning() {
        if (phase == MatchPhase.MATCH_OVER)
            return false;
        return phase != MatchPhase.LIVE || !practice;
    }

    private static void advance(MinecraftServer server) {
        switch (phase) {
            case AGENT_SELECT -> {
                beginRound(server);
            }
            case BUY -> {
                phase = MatchPhase.LIVE;
                ticksLeft = LIVE_TICKS;
                Barriers.clear(server);
                announce(server, Text.literal("Round " + round + " is live").formatted(Formatting.GREEN));
            }
            case LIVE -> {
                endRound(server, Sides.DEFENDERS, "time ran out");
            }
            case POST_ROUND -> {
                beginRound(server);
            }
            default -> {

            }
        }

    }
    private static void beginRound(MinecraftServer server) {
        if (!switched && score[0] + score[1] >= HALF_ROUNDS)
            switchSides(server);
        round = score[0] + score[1] + 1;
        phase = MatchPhase.BUY;
        ticksLeft = (round == 1 || round == HALF_ROUNDS + 1) ? BUY_FIRST_TICKS : BUY_TICKS;
        practice = !bothSidesPresent(server);
        resetRound(server);
        Spawns.teleportAll(server, world, Maps.current());
        Barriers.place(server, world, Maps.current());
        announce(server, Text.literal("Round " + round + ": buy phase" + (practice ? " (no opponents)" : ""))
                .formatted(Formatting.YELLOW));
    }

    private static void switchSides(MinecraftServer server) {
        switched = true;
        TeamManager.switchSides(server);
        for (Sides s : Sides.values()) {
            for (ServerPlayerEntity p : TeamManager.members(server, s))
                AgentManager.resetUltPoints(p);
        }
        announce(server, Text.literal("Switching Sides, there is no odin here you wont win defenders gg").formatted(Formatting.GOLD));
    }

    private static void resetRound(MinecraftServer server) {
        discardValoEntities();
        dead.clear();
        spectating.clear();
        for (Sides s : Sides.values()) {
            for (ServerPlayerEntity p : TeamManager.members(server, s)) {
                p.setCameraEntity(p);
                p.changeGameMode(GameMode.ADVENTURE);
                p.setHealth(p.getMaxHealth());
                p.setAbsorptionAmount(0f);
                p.clearStatusEffects();
                p.extinguish();
                p.fallDistance = 0;
                AgentManager.roundReset(p);
            }
        }
    }

    private static void discardValoEntities() {
        if (world == null) return;
        List<Entity> remove = new ArrayList<>();
        for (Entity e : world.iterateEntities()) {
            if (e instanceof SoulOrbEntity || e instanceof LeerEntity)
                remove.add(e);
        }
        for (Entity e : remove)
            e.discard();
    }

    private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayerEntity p) || !contains(p))
            return true;
        return phase == MatchPhase.LIVE || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    private static boolean allowDeath(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayerEntity p) || !contains(p))
            return true;
        if (dead.contains(p.getUuid()))
            return false;
        p.setHealth(p.getMaxHealth());
        if (phase == MatchPhase.AGENT_SELECT || phase == MatchPhase.BUY) {
            Spawns.teleportOne(p.getServer(), world, Maps.current(), p);
            return false;
        }
        AgentManager.onDeath(p, source);
        MinecraftServer server = p.getServer();
        String by = source.getAttacker() instanceof ServerPlayerEntity k && k != p ? " (killed by " + k.getNameForScoreboard() + ")" : "";
        announce(server, Text.literal(p.getNameForScoreboard() + " was eliminated" + by).formatted(Formatting.GRAY));
        markDead(p);
        return false;
    }

    private static void markDead(ServerPlayerEntity p) {
        dead.add(p.getUuid());
        p.clearStatusEffects();
        p.extinguish();
        p.changeGameMode(GameMode.SPECTATOR);
        p.sendMessage(Text.literal("gg man you are dead <3 . press left click to switch the teammate you are spying on and fry them for whiffing or some shit. ").formatted(Formatting.RED), false);
    }

    private static List<ServerPlayerEntity> aliveTeammates(MinecraftServer server, ServerPlayerEntity p) {
        List<ServerPlayerEntity> out = new ArrayList<>();
        Sides side = TeamManager.sideOf(server, p);
        if (side == null)
            return out;
        for (ServerPlayerEntity m : TeamManager.members(server, side)) {
            if (m != p && !dead.contains(m.getUuid()))
                out.add(m);
        }
        out.sort(Comparator.comparing(ServerPlayerEntity::getNameForScoreboard));
        return out;
    }

    private static void updateSpectator(MinecraftServer server, ServerPlayerEntity p) {
        List<ServerPlayerEntity> mates = aliveTeammates(server,p);
        if (mates.isEmpty()) {
            spectating.remove(p.getUuid());
            if (p.getCameraEntity() != p)
                p.setCameraEntity(p);
            return;
        }
        UUID current = spectating.get(p.getUuid());
        ServerPlayerEntity target = null;
        for (ServerPlayerEntity m : mates) {
            if (m.getUuid().equals(current))
                target = m;
        }
        if (target == null) {
            target = mates.get(0);
            spectating.put(p.getUuid(), target.getUuid());
            p.sendMessage(Text.literal("Spectating "+ target.getNameForScoreboard()), true);
        }
        if (p.getCameraEntity() != target)
            p.setCameraEntity(target);
    }

    private static void cycleSpectator(ServerPlayerEntity p) {
        if (!isRunning() || !dead.contains(p.getUuid()))
            return;
        List<ServerPlayerEntity> mates = aliveTeammates(p.getServer(), p);
        if (mates.isEmpty())
            return;
        UUID current = spectating.get(p.getUuid());
        int next = 0;
        for (int i = 0; i < mates.size(); i++) {
            if (mates.get(i).getUuid().equals(current)) next = (i + 1) % mates.size();
        }
        ServerPlayerEntity target = mates.get(next);
        spectating.put(p.getUuid(), target.getUuid());
        p.setCameraEntity(target);
        p.sendMessage(Text.literal("Spectating " + target.getNameForScoreboard()), true);
    }

    public static int alive(MinecraftServer server, Sides side) {
        int n = 0;
        for (ServerPlayerEntity p : TeamManager.members(server, side)) {
            if (!dead.contains(p.getUuid()))
                n++;
        }
        return n;
    }

    private static void checkElimination(MinecraftServer server) {
        if (alive(server, Sides.ATTACKERS) == 0) {
            endRound(server, Sides.DEFENDERS, "all attackers eliminated");
        } else if (alive(server, Sides.DEFENDERS) == 0) {
            endRound(server, Sides.ATTACKERS, "all defenders eliminated");
        }
    }

    public static void endRound(MinecraftServer server, Sides winner, String reason) {
        lastWinner = practice ? null : winner;
        phase = MatchPhase.POST_ROUND;
        ticksLeft = POST_ROUND_TICKS;
        if (lastWinner == null) {
            announce(server, Text.literal("Round over (" + reason + ")").formatted(Formatting.GRAY));
            return;
        }
        score[groupOf(winner)]++;
        announce(server, Text.literal(winner.label + " win round " + round + " (" + reason + ")").formatted(winner.color));
        if (scoreOf(winner) >= ROUNDS_TO_WIN)
            matchOver(server, winner);
        else if (isSuddenDeath())
            announce(server, Text.literal("The next Round decides the match try hrder!").formatted(Formatting.GOLD));
    }

    private static void matchOver(MinecraftServer server, Sides winner) {
        phase = MatchPhase.MATCH_OVER;
        dead.clear();
        spectating.clear();
        for (Sides s : Sides.values()) {
            for (ServerPlayerEntity p : TeamManager.members(server, s)) {
                p.setCameraEntity(p);
                p.changeGameMode(GameMode.SPECTATOR);
            }
        }
        announce(server, Text.literal(winner.label + " win the match! " + scoreLine()).formatted(Formatting.GOLD));
        announce(server, Text.literal(" make the owner do /valorant start to play another match, /valorant end to end it and sends people back to their orginal positions").formatted(Formatting.GRAY));
    }

    private static void showTimer(MinecraftServer server) {
        int seconds = (Math.max(0, ticksLeft) + 19) / 20;
        String clock = (seconds / 60) + ":" + String.format("%02d", seconds % 60);
        String label = switch (phase) {
            case AGENT_SELECT -> "AGENT SELECT";
            case BUY -> "BUY PHASE";
            case LIVE -> practice ? "LIVE (no opponents)" : "LIVE";
            case POST_ROUND -> "ROUND OVER";
            case MATCH_OVER -> "MATCH OVER";
            default -> "";
        };
        String roundPart = phase == MatchPhase.AGENT_SELECT ? "" : " | Round " + round + " | " + scoreLine();
        Text text = Text.literal(label + roundPart + " | " + clock).formatted(Formatting.WHITE);
        for (Sides s : Sides.values()) {
            for (ServerPlayerEntity p : TeamManager.members(server, s))
                p.sendMessage(text, true);
        }
    }

    private static void announce(MinecraftServer server, Text text) {
        for (Sides s : Sides.values()) {
            for (ServerPlayerEntity p : TeamManager.members(server, s))
                p.sendMessage(text, false);
        }
    }

    private static boolean bothSidesPresent(MinecraftServer server) {
        return !TeamManager.members(server, Sides.ATTACKERS).isEmpty()
                && !TeamManager.members(server, Sides.DEFENDERS).isEmpty();
    }
}