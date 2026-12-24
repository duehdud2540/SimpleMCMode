package com.example.conveniencemod;

import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ToolActionsTest {
    @Test
    void slowerBlocksAreNeverIncludedEvenWithTinyDifferences() {
        assertFalse(ToolActions.atLeastAsFast(0.1F, Math.nextDown(0.1F)));
        assertTrue(ToolActions.atLeastAsFast(0.1F, 0.1F));
        assertTrue(ToolActions.atLeastAsFast(0.1F, 0.2F));
    }

    @Test
    void instantaneousAndUnbreakableBlocksAreHandled() {
        assertFalse(ToolActions.atLeastAsFast(Float.POSITIVE_INFINITY, 1));
        assertTrue(ToolActions.atLeastAsFast(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY));
        assertFalse(ToolActions.atLeastAsFast(0.1F, 0));
        assertFalse(ToolActions.atLeastAsFast(0, 0.1F));
        assertFalse(ToolActions.atLeastAsFast(0.1F, Float.NaN));
    }

    @Test
    void allHoeSizesAreCenteredUniqueHorizontalSquares() {
        BlockPos center = new BlockPos(-14, 70, 31);
        for (int radius = 0; radius <= 3; radius++) {
            var positions = ToolActions.square(center, Direction.Axis.Y, radius);
            assertEquals((radius * 2 + 1) * (radius * 2 + 1), positions.size());
            assertEquals(positions.size(), new HashSet<>(positions).size());
            assertEquals(center, positions.getFirst());
            for (BlockPos pos : positions) {
                assertEquals(center.getY(), pos.getY());
                assertTrue(Math.abs(pos.getX() - center.getX()) <= radius);
                assertTrue(Math.abs(pos.getZ() - center.getZ()) <= radius);
            }
        }
    }

    @Test
    void pickaxePlaneFollowsEachPossibleFaceAxis() {
        BlockPos center = new BlockPos(12, -40, 5);
        for (Direction.Axis axis : Direction.Axis.values()) {
            var positions = ToolActions.square(center, axis, 1);
            assertEquals(9, new HashSet<>(positions).size());
            assertEquals(8, positions.stream().filter(pos -> !pos.equals(center)).count());
            for (BlockPos pos : positions) {
                assertEquals(axis.choose(center.getX(), center.getY(), center.getZ()),
                        axis.choose(pos.getX(), pos.getY(), pos.getZ()));
                assertTrue(pos.distSqr(center) <= 2);
            }
        }
    }

    @Test
    void oversizedOrNegativeAreasAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> ToolActions.square(BlockPos.ZERO, Direction.Axis.Y, -1));
        assertThrows(IllegalArgumentException.class, () -> ToolActions.square(BlockPos.ZERO, Direction.Axis.Y, 4));
    }
}
