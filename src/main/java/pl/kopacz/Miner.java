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
import java.util.*;

public class Miner {
    public static boolean running;
    public static BlockPos target, pos1, pos2;
    private static int wait, stuck;
    private static BlockPos goal;
    private static double bestDist;
    private static boolean walking;
    private static final Set<BlockPos> skipped = new HashSet<>();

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
        goal = null;
        skipped.clear();
        msg("Start");
    }

    public static void stop(String why) {
        running = false;
        target = null;
        Minecraft mc = Minecraft.getInstance();
        release(mc);
        if (mc.gameMode != null) mc.gameMode.stopDestroyBlock();
        msg(why);
    }

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.gameMode == null) {
            release(mc); running = false; target = null; pos1 = null; pos2 = null;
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
            if (target == null) {
                if (Config.INSTANCE.autoWalk) walk(mc);
                else release(mc);
                return;
            }
        }
        release(mc);
        goal = null;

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

    private static void release(Minecraft mc) {
        if (!walking) return;
        walking = false;
        mc.options.keyUp.setDown(false);
        mc.options.keyJump.setDown(false);
    }

    // proste chodzenie w linii prostej: skacze na 1 blok, nie wchodzi w przepasc ani lawe
    private static void walk(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (goal == null || !wanted(mc, goal)) {
            goal = nearest(mc);
            stuck = 0;
            bestDist = Double.MAX_VALUE;
            if (goal == null) {
                release(mc);
                stop("Brak bloków, do których da się dojść - stop");
                return;
            }
        }
        double dx = goal.getX() + 0.5 - p.getX(), dz = goal.getZ() + 0.5 - p.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist < bestDist - 0.3) { bestDist = dist; stuck = 0; } else stuck++;

        BlockPos ahead = BlockPos.containing(p.getX() + dx / Math.max(dist, 0.01),
                p.getY(), p.getZ() + dz / Math.max(dist, 0.01));
        if (stuck > 60 || dist < 0.7 || !safe(mc, ahead)) {
            skipped.add(goal);
            goal = null;
            release(mc);
            return;
        }
        p.setYRot((float) Math.toDegrees(Math.atan2(dz, dx)) - 90f);
        p.setXRot(20f);
        walking = true;
        mc.options.keyUp.setDown(true);
        mc.options.keyJump.setDown(p.horizontalCollision && p.onGround());
    }

    private static boolean safe(Minecraft mc, BlockPos feet) {
        for (int i = 1; i >= -3; i--) {
            BlockPos b = feet.above(i);
            if (mc.level.getFluidState(b).is(FluidTags.LAVA)) return false;
            if (i <= 0 && !mc.level.getBlockState(b).getCollisionShape(mc.level, b).isEmpty()) return true;
        }
        return false;
    }

    private static BlockPos nearest(Minecraft mc) {
        Config c = Config.INSTANCE;
        BlockPos me = mc.player.blockPosition();
        BlockPos from = me.offset(-24, -3, -24), to = me.offset(24, 5, 24);
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (BlockPos b : BlockPos.betweenClosed(from, to)) {
            if (c.onlyArea && !inArea(b)) continue;
            double score = b.distSqr(me);
            if (score < bestScore && !skipped.contains(b) && wanted(mc, b)) {
                best = b.immutable();
                bestScore = score;
            }
        }
        return best;
    }

    private static boolean valid(Minecraft mc, BlockPos pos) {
        if (!wanted(mc, pos)) return false;
        if (mc.player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > mc.player.blockInteractionRange()) return false;
        return !Config.INSTANCE.onlyVisible || hit(mc, pos).getBlockPos().equals(pos);
    }

    private static boolean wanted(Minecraft mc, BlockPos pos) {
        Config c = Config.INSTANCE;
        BlockState s = mc.level.getBlockState(pos);
        if (s.isAir() || s.getShape(mc.level, pos).isEmpty() || s.getDestroySpeed(mc.level, pos) < 0) return false;
        if (!c.allBlocks && !c.blocks.contains(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString())) return false;
        if (c.onlyArea && !inArea(pos)) return false;
        if (c.noUnderFeet && pos.getY() < mc.player.blockPosition().getY()) return false;
        if (c.avoidLava)
            for (Direction d : Direction.values())
                if (mc.level.getFluidState(pos.relative(d)).is(FluidTags.LAVA)) return false;
        return true;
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
