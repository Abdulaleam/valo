package rainy.valo.match;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

public final class TeamCommands {
    private static final List<String> SIDE_IDS = List.of(Sides.ATTACKERS.id, Sides.DEFENDERS.id);

    private TeamCommands() {}

    private static boolean locked() {
        return MatchManager.isRunning();
    }

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("valorant")
                .then(CommandManager.literal("team")
                        .then(CommandManager.literal("join")
                                .then(CommandManager.argument("side", StringArgumentType.word())
                                        .suggests((ctx, builder) -> CommandSource.suggestMatching(SIDE_IDS, builder))
                                        .executes(ctx -> join(ctx.getSource(), ctx.getSource().getPlayerOrThrow(),
                                                StringArgumentType.getString(ctx, "side")))
                                        .then(CommandManager.argument("player", EntityArgumentType.player())
                                                .requires(src -> src.hasPermissionLevel(2))
                                                .executes(ctx -> join(ctx.getSource(), EntityArgumentType.getPlayer(ctx, "player"),
                                                        StringArgumentType.getString(ctx, "side"))))))
                        .then(CommandManager.literal("leave")
                                .executes(ctx -> leave(ctx.getSource(), ctx.getSource().getPlayerOrThrow()))
                                .then(CommandManager.argument("player", EntityArgumentType.player())
                                        .requires(src -> src.hasPermissionLevel(2))
                                        .executes(ctx -> leave(ctx.getSource(), EntityArgumentType.getPlayer(ctx, "player")))))
                        .then(CommandManager.literal("list").executes(ctx -> list(ctx.getSource())))
                        .then(CommandManager.literal("clear")
                                .requires(src -> src.hasPermissionLevel(2))
                                .executes(ctx -> {
                                    if (locked()) {
                                        ctx.getSource().sendError(Text.literal("I'm Sorry gang, No team switching mid game"));
                                        return 0;
                                    }
                                    TeamTools.clearAll(ctx.getSource().getServer());
                                    ctx.getSource().sendFeedback(() -> Text.literal("Both teams cleared"), true);
                                    return 1;
                                }))));
    }

    private static int join(ServerCommandSource src, ServerPlayerEntity target, String sideId) {
        Sides side = Sides.parse(sideId);
        if (side == null) {
            src.sendError(Text.literal("Pick attackers or defenders"));
            return 0;
        }
        if (locked()) {
            src.sendError(Text.literal("I'm Sorry gang, No team switching mid game"));
            return 0;
        }
        TeamManager.join(src.getServer(), target, side);
        target.sendMessage(Text.literal("Joined ").append(Text.literal(side.label).formatted(side.color)), false);
        if (src.getPlayer() != target) {
            src.sendFeedback(() -> Text.literal(target.getName().getString() + " joined ")
                    .append(Text.literal(side.label).formatted(side.color)), false);
        }
        return 1;
    }

    private static int leave(ServerCommandSource src, ServerPlayerEntity target) {
        if (locked()) {
            src.sendError(Text.literal("I'm Sorry gang, No team switching mid game"));
            return 0;
        }
        TeamManager.leave(src.getServer(), target);
        target.sendMessage(Text.literal("You abonddanded your team"), false);
        if (src.getPlayer() != target) {
            src.sendFeedback(() -> Text.literal(target.getName().getString() + " left their team"), false);
        }
        return 1;
    }

    private static int list(ServerCommandSource src) {
        for (Sides side : Sides.values()) {
            List<String> names = TeamTools.names(src.getServer(), side);
            MutableText line = Text.literal(side.label + " (" + names.size() + "): ").formatted(side.color);
            if (names.isEmpty())
                line.append(Text.literal("nobody").formatted(Formatting.GRAY));
            for (int i = 0; i < names.size(); i++) {
                if (i > 0) line.append(Text.literal(", "));
                boolean online = src.getServer().getPlayerManager().getPlayer(names.get(i)) != null;
                line.append(Text.literal(names.get(i)).formatted(online ? Formatting.WHITE : Formatting.GRAY));
            }
            src.sendFeedback(() -> line, false);
        }
        if (locked())
            src.sendFeedback(() -> Text.literal("I'm Sorry gang, No team switching mid game").formatted(Formatting.YELLOW), false);
        return 1;
    }
}
