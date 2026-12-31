package rainy.valo.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import rainy.valo.Valo;

public record SpectateCyclePayload() implements CustomPayload {

    public static final Id<SpectateCyclePayload> ID = new Id<>(Identifier.of(Valo.MOD_ID, "spectate_cycle"));
    public static final PacketCodec<RegistryByteBuf, SpectateCyclePayload> CODEC = PacketCodec.unit(new SpectateCyclePayload());
    @Override
    public Id<? extends CustomPayload> getId() {
        return null;
    }
}
