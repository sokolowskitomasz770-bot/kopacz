package pl.kopacz;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class Miner {
    public static boolean running;
    public static BlockPos target, pos1, pos2;
    private static int wait;

    public static void msg(String s) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) p.displayClientMessage(Component.literal("[Kopacz] " + s), true);
    }

    public static void toggle() {
        if (running) { stop("Stop"); return; }
        Config c = Config.INSTANCE;
        if (!c.allBlocks && c.blocks.isEmpty()) { msg("Wybierz bloki w GUI (U)"); return; }
        if (c.onlyArea && (pos1 == null || pos2 == null)) { msg("Zaznacz obszar różdżką"); return; }
        running = true;
        msg("Start");
    }

    public static void stop(String why) {
        running = false;
        target = null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode != null) mc.gameMode.stopDestroyBlock();
        msg(why);
    }

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.gameMode == null) {
            running = false; target = null; pos1 = null; pos2 = null;
            return;
        }
        if (!running) return;
        Config c = Config.INSTANCE;
        if (mc.screen != null) return;
        if (c.stopHurt && p.hurtTime > 0) { stop("Dostałeś obrażenia - stop"); return; }
        if (c.stopFull && p.getInventory().getFreeSlot() == -1) { stop("Pełny ekwipunek - stop"); return; }
        if (wait > 0) { wait--; return; }

        if (target == null || !valid(mc, target)) {
            boolean had = target != null;
            target = null;
            if (had && c.delay > 0) { wait = c.delay; return; }
            target = find(mc);
            if (target == null) return;
        }

        BlockState state = mc.level.getBlockState(target);
        if (c.autoTool) pickTool(p, state);
        ItemStack held = p.getMainHandItem();
        if (c.saveTool && held.isDamageableItem() && held.getMaxDamage() - held.getDamageValue() <= 10) {
            stop("Narzędzie prawie zniszczone - stop");
            return;
        }
        if (c.rotate) look(p, Vec3.atCenterOf(target));
        Direction side = hit(mc, target).getDirection();
        if (mc.gameMode.continueDestroyBlock(target, side)) p.swing(InteractionHand.MAIN_HAND);
    }

    private static BlockHitResult hit(Minecraft mc, BlockPos pos) {
        return mc.level.clip(new ClipContext(mc.player.getEyePosition(), Vec3.atCenterOf(pos),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
    }

    private static boolean valid(Minecraft mc, BlockPos pos) {
        Config c = Config.INSTANCE;
        BlockState s = mc.level.getBlockState(pos);
        if (s.isAir() || s.getShape(mc.level, pos).isEmpty() || s.getDestroySpeed(mc.level, pos) < 0) return false;
        if (!c.allBlocks && !c.blocks.contains(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString())) return false;
        if (c.onlyArea && !inArea(pos)) return false;
        if (c.noUnderFeet && pos.getY() < mc.player.blockPosition().getY()) return false;
        if (mc.player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > mc.player.blockInteractionRange()) return false;
        if (c.avoidLava)
            for (Direction d : Direction.values())
                if (mc.level.getFluidState(pos.relative(d)).is(FluidTags.LAVA)) return false;
        return !c.onlyVisible || hit(mc, pos).getBlockPos().equals(pos);
    }

    private static boolean inArea(BlockPos p) {
        if (pos1 == null || pos2 == null) return false;
        return between(p.getX(), pos1.getX(), pos2.getX())
                && between(p.getY(), pos1.getY(), pos2.getY())
                && between(p.getZ(), pos1.getZ(), pos2.getZ());
    }

    private static boolean between(int v, int a, int b) {
        return v >= Math.min(a, b) && v <= Math.max(a, b);
    }

    private static BlockPos find(Minecraft mc) {
        BlockPos me = BlockPos.containing(mc.player.getEyePosition());
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (BlockPos b : BlockPos.betweenClosed(me.offset(-6, -6, -6), me.offset(6, 6, 6))) {
            double score = b.distSqr(me) - (Config.INSTANCE.topDown ? b.getY() * 1000.0 : 0);
            if (score < bestScore && valid(mc, b)) {
                best = b.immutable();
                bestScore = score;
            }
        }
        return best;
    }

    private static void pickTool(LocalPlayer p, BlockState s) {
        int best = p.getInventory().getSelectedSlot();
        float speed = p.getInventory().getItem(best).getDestroySpeed(s);
        for (int i = 0; i < 9; i++) {
            float v = p.getInventory().getItem(i).getDestroySpeed(s);
            if (v > speed) { speed = v; best = i; }
        }
        p.getInventory().setSelectedSlot(best);
    }

    private static void look(LocalPlayer p, Vec3 to) {
        Vec3 d = to.subtract(p.getEyePosition());
        p.setYRot((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90f);
        p.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
    }
}
