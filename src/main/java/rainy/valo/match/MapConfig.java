package rainy.valo.match;

import java.util.List;

public record MapConfig(String id, String name, Spawn attackers, Spawn defenders, List<Region> barriers) {
    public record Spawn(int x, int y, int z, float yaw, float pitch) {
        public int rightX() {
            return (int) Math.round(-Math.cos(Math.toRadians(yaw)));
        }
        public int rightZ() {
            return (int) Math.round(-Math.sin(Math.toRadians(yaw)));
        }
    }

    public record Region(int x1, int y1, int z1, int x2, int y2, int z2) {
        public int minX() {
            return Math.min(x1, x2);
        }
        public int maxX() {
            return Math.max(x1, x2);
        }
        public int minY() {
            return Math.min(y1, y2);
        }

        public int maxY() {
            return Math.max(y1, y2);
        }

        public int minZ() {
            return Math.min(z1, z2);
        }

        public int maxZ() {
            return Math.max(z1, z2);
        }
    }

    public Spawn spawnFor(Sides side) {
        return side == Sides.ATTACKERS ? attackers : defenders;
    }

}
