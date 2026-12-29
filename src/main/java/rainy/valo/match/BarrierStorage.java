package rainy.valo.match;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

public class BarrierStorage extends PersistentState {
    private static final String KEY = "valorant_barriers";
    public static final PersistentState.Type<BarrierStorage> TYPE =
            new PersistentState.Type<>(BarrierStorage::new, BarrierStorage::fromNbt, null);

    private String dimension = "";
    private long[] positions = new long[0];

    public static BarrierStorage get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, KEY);
    }

    public static BarrierStorage fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        BarrierStorage storage = new BarrierStorage();
        storage.dimension = nbt.getString("dimension");
        storage.positions = nbt.getLongArray("positions");
        return storage;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        nbt.putString("dimension", dimension);
        nbt.putLongArray("positions", positions);
        return nbt;
    }

    public String dimension() {
        return dimension;
    }

    public long[] positions() {
        return positions;
    }

    public void set(String dimension, long[] positions) {
        this.dimension = dimension;
        this.positions = positions;
        markDirty();
    }

    public void clear() {
        if (positions.length == 0 && dimension.isEmpty())
            return;
        dimension = "";
        positions = new long[0];
        markDirty();
    }
}
