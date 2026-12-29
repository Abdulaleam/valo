package rainy.valo.match;

import java.util.List;
import java.util.Map;

public final class Maps {
    private Maps() {
    }
    public static final MapConfig HAVEN = new MapConfig("haven", "Haven",
            new MapConfig.Spawn(1, -47, 87, 181.6f, 0.1f),
            new MapConfig.Spawn(18, -47, -37, 1.6f, 0.1f),
            List.of(
                    new MapConfig.Region(-18, -47, 75, 7, -40, 75),
                    new MapConfig.Region(29, -48, -30, 9, -37, -30)
            ));
    public static MapConfig current() {
        return HAVEN;
    }
}
