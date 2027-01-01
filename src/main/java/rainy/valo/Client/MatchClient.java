package rainy.valo.Client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import rainy.valo.network.MatchSyncPayload;

public final class MatchClient {
    private MatchClient() {}

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(MatchSyncPayload.ID, ((payload, context) -> MatchHudState.update(payload)));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(MatchHudState::clear));
        HudRenderCallback.EVENT.register(MatchHud::render);
    }
}
