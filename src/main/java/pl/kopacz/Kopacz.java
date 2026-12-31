package pl.kopacz;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class Kopacz implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping gui = key("key.kopacz.gui", GLFW.GLFW_KEY_U);
        KeyMapping start = key("key.kopacz.start", GLFW.GLFW_KEY_J);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (gui.consumeClick()) mc.setScreen(new KopaczScreen());
            while (start.consumeClick()) Miner.toggle();
            Miner.tick(mc);
        });

        AttackBlockCallback.EVENT.register((player, level, hand, pos, dir) -> {
            if (!level.isClientSide() || !isWand(player.getItemInHand(hand))) return InteractionResult.PASS;
            if (!pos.equals(Miner.pos1)) { Miner.pos1 = pos.immutable(); Miner.msg("Punkt 1: " + text(pos)); }
            return InteractionResult.FAIL;
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!level.isClientSide() || hand != InteractionHand.MAIN_HAND || !isWand(player.getItemInHand(hand)))
                return InteractionResult.PASS;
            Miner.pos2 = hit.getBlockPos().immutable();
            Miner.msg("Punkt 2: " + text(Miner.pos2));
            return InteractionResult.FAIL;
        });

        ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(literal("kopacz")
                .then(literal("wand").executes(x -> setWand())
                        .then(literal("zamien").executes(x -> setWand()))
                        .then(literal("usun").executes(x -> {
                            Config.INSTANCE.wand = ""; Config.save(); Miner.msg("Różdżka wyłączona"); return 1;
                        })))
                .then(literal("start").executes(x -> { if (!Miner.running) Miner.toggle(); return 1; }))
                .then(literal("stop").executes(x -> { Miner.stop("Stop"); return 1; }))
                .then(literal("wyczysc").executes(x -> {
                    Miner.pos1 = null; Miner.pos2 = null; Miner.msg("Obszar wyczyszczony"); return 1;
                }))));
    }

    private static KeyMapping key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyMapping(name, InputConstants.Type.KEYSYM, code, KeyMapping.Category.MISC));
    }

    private static String text(BlockPos p) {
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }

    private static boolean isWand(ItemStack s) {
        return !s.isEmpty() && BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals(Config.INSTANCE.wand);
    }

    public static int setWand() {
        var p = Minecraft.getInstance().player;
        if (p == null || p.getMainHandItem().isEmpty()) { Miner.msg("Weź przedmiot do ręki"); return 0; }
        Config.INSTANCE.wand = BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).toString();
        Config.save();
        Miner.msg("Różdżka: " + Config.INSTANCE.wand + " (LPM = punkt 1, PPM = punkt 2)");
        return 1;
    }
}
