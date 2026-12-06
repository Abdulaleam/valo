package rainy.valo.match;

import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.List;

public final class TeamTools {
    private TeamTools() {
    }

    public static List<String> names(MinecraftServer server, Sides side) {
        return new ArrayList<>(TeamManager.team(server, side).getPlayerList());
    }

    public static void clearAll(MinecraftServer server) {
        Scoreboard sb = server.getScoreboard();
        for (Sides side : Sides.values()) {
            Team team = TeamManager.team(server, side);
            for (String name: new ArrayList<>(team.getPlayerList()))
                sb.removeScoreHolderFromTeam(name, team);
        }
    }
}
