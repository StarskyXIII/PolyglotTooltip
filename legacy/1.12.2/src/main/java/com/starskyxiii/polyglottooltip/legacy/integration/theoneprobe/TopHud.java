package com.starskyxiii.polyglottooltip.legacy.integration.theoneprobe;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import com.starskyxiii.polyglottooltip.legacy.Config;
import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.integration.hud.HudNames;
import com.starskyxiii.polyglottooltip.legacy.minecraft.FluidSecondaryNames;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ItemNames;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryNames;

import mcjty.theoneprobe.apiimpl.ProbeInfo;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class TopHud {
    private static final Map<ProbeInfo, Origin> ORIGINS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final ThreadLocal<RenderFrame> FRAME = new ThreadLocal<>();

    private TopHud() {}

    public static void registerBlock(int dimension, BlockPos pos, ProbeInfo info) {
        if (info != null && pos != null) {
            register(info, new BlockOrigin(dimension, pos.func_185334_h()));
        }
    }

    public static void registerEntity(UUID id, ProbeInfo info) {
        if (info != null && id != null) {
            register(info, new EntityOrigin(id));
        }
    }

    static void register(ProbeInfo info, Origin origin) {
        ORIGINS.put(info, origin);
    }

    static Origin origin(ProbeInfo info) {
        return ORIGINS.get(info);
    }

    public static void beginRender(ProbeInfo info) {
        RenderFrame previous = currentFrame();
        RenderFrame frame = new RenderFrame(info, previous);
        FRAME.set(frame);
        IntegrationGuard guard = TopIntegration.active;
        if (guard == null || info == null) {
            return;
        }
        for (RenderFrame parent = previous; parent != null; parent = parent.previous) {
            if (parent.info == info) {
                return;
            }
        }
        guard.run(() -> {
            frame.edits = new TopElements(Config.settings().hudPrefix());
            boolean prepared = false;
            try {
                Origin origin = origin(info);
                if (origin != null) {
                    frame.edits.header(info.getElements(), origin);
                }
                frame.edits.fluids(info.getElements(), stack -> FluidSecondaryNames.names(stack).names());
                prepared = true;
            } finally {
                if (!prepared) {
                    frame.edits.undo();
                }
            }
        });
    }

    public static RenderFrame currentFrame() {
        return FRAME.get();
    }

    public static void endRender() {
        RenderFrame frame = currentFrame();
        if (frame != null) {
            if (frame.previous == null) {
                FRAME.remove();
            } else {
                FRAME.set(frame.previous);
            }
            if (frame.edits != null) {
                frame.edits.undo();
            }
        }
    }

    public static void restore(RenderFrame previous) {
        while (currentFrame() != null && currentFrame() != previous) {
            endRender();
        }
    }

    public static final class RenderFrame {
        private final ProbeInfo info;
        private final RenderFrame previous;
        private TopElements edits;

        private RenderFrame(ProbeInfo info, RenderFrame previous) {
            this.info = info;
            this.previous = previous;
        }
    }

    interface Origin {
        SecondaryNames names(ItemStack headerStack);
    }

    static final class BlockOrigin implements Origin {
        final int dimension;
        final BlockPos pos;

        BlockOrigin(int dimension, BlockPos pos) {
            this.dimension = dimension;
            this.pos = pos;
        }

        @Override
        public SecondaryNames names(ItemStack headerStack) {
            Minecraft mc = Minecraft.func_71410_x();
            World world = mc.field_71441_e;
            if (world == null || world.field_73011_w.getDimension() != dimension || !world.func_175667_e(pos)) {
                return SecondaryNames.EMPTY;
            }
            IBlockState state = world.func_180495_p(pos);
            Block block = state.func_177230_c();
            Fluid fluid = FluidRegistry.lookupFluidForBlock(block);
            if (fluid != null) {
                return FluidSecondaryNames.names(new FluidStack(fluid, Fluid.BUCKET_VOLUME));
            }
            SecondaryNames names = ItemNames.of(headerStack);
            if (!names.isEmpty()) {
                return names;
            }
            RayTraceResult hit = mc.field_71476_x;
            RayTraceResult target = hit != null && hit.field_72313_a == RayTraceResult.Type.BLOCK
                    && pos.equals(hit.func_178782_a()) ? hit
                    : new RayTraceResult(new Vec3d(pos).func_72441_c(0.5, 0.5, 0.5), EnumFacing.UP, pos);
            return HudNames.block(block, () -> block.getPickBlock(state, target, world, pos, mc.field_71439_g));
        }
    }

    static final class EntityOrigin implements Origin {
        final UUID id;

        EntityOrigin(UUID id) {
            this.id = id;
        }

        @Override
        public SecondaryNames names(ItemStack ignored) {
            World world = Minecraft.func_71410_x().field_71441_e;
            if (world != null) {
                for (Entity entity : world.field_72996_f) {
                    if (id.equals(entity.getPersistentID())) {
                        return HudNames.entity(entity);
                    }
                }
            }
            return SecondaryNames.EMPTY;
        }
    }
}
