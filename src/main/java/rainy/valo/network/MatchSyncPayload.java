// [NEW] whole file.
package rainy.valo.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import rainy.valo.Valo;
import rainy.valo.match.MatchPhase;
import rainy.valo.match.Sides;

public record MatchSyncPayload(MatchPhase phase, int round, int ticksLeft, boolean clockRunning, Sides side,
                               Team attackers, Team defenders, Sides lastWinner,
                               boolean suddenDeath, boolean practice, boolean planted) implements CustomPayload {
    public record Team(int score, int alive, int total) {
        private static final Team NONE = new Team(0, 0, 0);
    }

    public static final MatchSyncPayload CLOSED = new MatchSyncPayload(MatchPhase.IDLE, 0, 0, false, null,
            Team.NONE, Team.NONE, null, false, false, false);
    public static final Id<MatchSyncPayload> ID = new Id<>(Identifier.of(Valo.MOD_ID, "match_sync"));
    public static final PacketCodec<RegistryByteBuf, MatchSyncPayload> CODEC =
            PacketCodec.of(MatchSyncPayload::write, MatchSyncPayload::read);

    public Team team(Sides which) {
        return which == Sides.ATTACKERS ? attackers : defenders;
    }

    public MatchSyncPayload withTicksLeft(int ticks) {
        return new MatchSyncPayload(phase, round, ticks, clockRunning, side, attackers, defenders, lastWinner,
                suddenDeath, practice, planted);
    }

    private void write(RegistryByteBuf buf) {
        writeEnum(buf, phase);
        buf.writeVarInt(round);
        buf.writeVarInt(ticksLeft);
        buf.writeBoolean(clockRunning);
        writeEnum(buf, side);
        writeTeam(buf, attackers);
        writeTeam(buf, defenders);
        writeEnum(buf, lastWinner);
        buf.writeBoolean(suddenDeath);
        buf.writeBoolean(practice);
        buf.writeBoolean(planted);
    }

    private static MatchSyncPayload read(RegistryByteBuf buf) {
        return new MatchSyncPayload(readEnum(buf, MatchPhase.values()), buf.readVarInt(), buf.readVarInt(),
                buf.readBoolean(), readEnum(buf, Sides.values()), readTeam(buf), readTeam(buf),
                readEnum(buf, Sides.values()), buf.readBoolean(), buf.readBoolean(), buf.readBoolean());
    }

    private static void writeTeam(RegistryByteBuf buf, Team t) {
        buf.writeVarInt(t.score);
        buf.writeVarInt(t.alive);
        buf.writeVarInt(t.total);
    }

    private static Team readTeam(RegistryByteBuf buf) {
        return new Team(buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    private static void writeEnum(RegistryByteBuf buf, Enum<?> value) {
        buf.writeVarInt(value == null ? 0 : value.ordinal() + 1);
    }

    private static <T> T readEnum(RegistryByteBuf buf, T[] values) {
        int i = buf.readVarInt();
        return i == 0 ? null : values[i - 1];
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
