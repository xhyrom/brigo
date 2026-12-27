package dev.xhyrom.brigo.glyph;

import java.util.Objects;

/**
 * Version-independent block position used by suggestion providers.
 */
public final class BlockCoordinates {
    public final int x;
    public final int y;
    public final int z;

    public BlockCoordinates(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BlockCoordinates)) return false;
        BlockCoordinates that = (BlockCoordinates) o;
        return x == that.x && y == that.y && z == that.z;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y, z);
    }

    @Override
    public String toString() {
        return x + ", " + y + ", " + z;
    }
}
