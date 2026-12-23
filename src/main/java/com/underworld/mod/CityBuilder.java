package com.underworld.mod;

import com.underworld.mod.core.CityPlan;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/** Places the fixed layout once, at x=0 z=0. Block y is the ground surface. */
public final class CityBuilder {
    private CityBuilder() {}

    public static void build(ServerWorld w, CityPlan city, int y) {
        int width = CityPlan.COLS * CityPlan.CELL, depth = CityPlan.ROWS * CityPlan.CELL;
        for (int x = -4; x <= width + 4; x++)
            for (int z = -4; z <= depth + 4; z++) {
                int mx = Math.floorMod(x, CityPlan.CELL), mz = Math.floorMod(z, CityPlan.CELL);
                boolean road = mx <= 2 || mx >= 30 || mz <= 2 || mz >= 30;
                set(w, x, y, z, road ? Blocks.GRAY_CONCRETE : Blocks.SMOOTH_STONE);
                for (int h = 1; h <= 8; h++) set(w, x, y + h, z, Blocks.AIR);
            }
        for (CityPlan.Lot l : city.lots) lot(w, l, y);
    }

    private static void lot(ServerWorld w, CityPlan.Lot l, int y) {
        int x0 = l.x(), z0 = l.z(), end = CityPlan.LOT - 1;
        switch (l.kind()) {
            case PARK -> {
                for (int x = 0; x <= end; x++)
                    for (int z = 0; z <= end; z++) set(w, x0 + x, y, z0 + z, Blocks.GRASS_BLOCK);
                for (int[] p : new int[][]{{3, 3}, {15, 4}, {5, 14}, {14, 15}}) {
                    for (int h = 1; h <= 4; h++) set(w, x0 + p[0], y + h, z0 + p[1], Blocks.OAK_LOG);
                    set(w, x0 + p[0], y + 5, z0 + p[1], Blocks.GLOWSTONE);
                }
            }
            case PARKING -> {
                for (int x = 0; x <= end; x += 4)
                    for (int z = 0; z <= end; z++) set(w, x0 + x, y, z0 + z, Blocks.WHITE_CONCRETE);
            }
            default -> {
                Block wall = switch (l.kind()) {
                    case PIZZA -> Blocks.RED_TERRACOTTA;
                    case POLICE -> Blocks.BLUE_CONCRETE;
                    case WAREHOUSE -> Blocks.IRON_BLOCK;
                    case OFFICE -> Blocks.QUARTZ_BLOCK;
                    case HIDEOUT, BAR -> Blocks.POLISHED_BLACKSTONE;
                    default -> Blocks.BRICKS;
                };
                for (int x = 0; x <= end; x++)
                    for (int z = 0; z <= end; z++) {
                        boolean edge = x == 0 || z == 0 || x == end || z == end;
                        set(w, x0 + x, y, z0 + z, Blocks.OAK_PLANKS);
                        set(w, x0 + x, y + 5, z0 + z, Blocks.SMOOTH_STONE);
                        if (!edge) continue;
                        for (int h = 1; h <= 4; h++) {
                            boolean doorway = z == end && (x == 9 || x == 10) && h <= 2;
                            boolean window = h == 2 && (x + z) % 4 == 2;
                            set(w, x0 + x, y + h, z0 + z, doorway ? Blocks.AIR : window ? Blocks.GLASS : wall);
                        }
                    }
                for (int x = 4; x <= 16; x += 6)
                    for (int z = 4; z <= 16; z += 6) set(w, x0 + x, y + 4, z0 + z, Blocks.GLOWSTONE);
                furnish(w, l, y);
            }
        }
    }

    private static void furnish(ServerWorld w, CityPlan.Lot l, int y) {
        int x = l.x(), z = l.z();
        switch (l.kind()) {
            case PIZZA -> {
                for (int i = 1; i <= 18; i++) if (i != 9) set(w, x + i, y + 1, z + 7, Blocks.SMOOTH_QUARTZ);
                for (int i = 2; i <= 5; i++) set(w, x + i, y + 1, z + 1, Blocks.SMOKER);
                for (int i = 14; i <= 17; i++) set(w, x + i, y + 1, z + 1, Blocks.BARREL);
                for (int i = 3; i <= 15; i += 4) set(w, x + i, y + 1, z + 13, Blocks.OAK_FENCE);
            }
            case APARTMENT, HOUSE -> {
                set(w, x + 2, y + 1, z + 2, Blocks.WHITE_WOOL);
                set(w, x + 5, y + 1, z + 1, Blocks.CRAFTING_TABLE);
                set(w, x + 6, y + 1, z + 1, Blocks.FURNACE);
                set(w, x + 15, y + 1, z + 2, Blocks.BOOKSHELF);
                set(w, x + 17, y + 1, z + 17, Blocks.CAULDRON);
            }
            default -> {
                for (int i = 3; i <= 15; i += 4) set(w, x + i, y + 1, z + 3, Blocks.BARREL);
            }
        }
    }

    private static void set(ServerWorld w, int x, int y, int z, Block b) {
        w.setBlockState(new BlockPos(x, y, z), b.getDefaultState(), Block.NOTIFY_LISTENERS);
    }
}
