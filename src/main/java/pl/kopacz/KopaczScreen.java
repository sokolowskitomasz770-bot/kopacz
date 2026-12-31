package pl.kopacz;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import java.util.*;
import java.util.function.*;

public class KopaczScreen extends Screen {
    private static final int ROWS = 7;
    private final Button[] rows = new Button[ROWS];
    private final List<String> found = new ArrayList<>();
    private final Config c = Config.INSTANCE;
    private String query = "";
    private int page;

    public KopaczScreen() { super(Component.literal("Kopacz")); }

    @Override
    protected void init() {
        int left = width / 2 - 205, right = width / 2 + 5;
        EditBox box = new EditBox(font, left, 22, 200, 18, Component.literal("Szukaj"));
        box.setValue(query);
        box.setResponder(s -> { query = s; page = 0; refresh(); });
        addRenderableWidget(box);
        for (int i = 0; i < ROWS; i++) {
            int n = i;
            rows[i] = button(left, 44 + i * 20, 200, "", () -> {
                int k = page * ROWS + n;
                if (k >= found.size()) return;
                if (!c.blocks.remove(found.get(k))) c.blocks.add(found.get(k));
                refresh();
            });
        }
        button(left, 186, 60, "<", () -> { if (page > 0) page--; refresh(); });
        button(left + 62, 186, 76, "Odznacz", () -> { c.blocks.clear(); refresh(); });
        button(left + 140, 186, 60, ">", () -> { if ((page + 1) * ROWS < found.size()) page++; refresh(); });

        int y = 22;
        toggle(right, y, "Wszystkie bloki", () -> c.allBlocks, v -> c.allBlocks = v);
        toggle(right, y += 16, "Tylko w obszarze", () -> c.onlyArea, v -> c.onlyArea = v);
        toggle(right, y += 16, "Auto narzędzie", () -> c.autoTool, v -> c.autoTool = v);
        toggle(right, y += 16, "Chroń narzędzie", () -> c.saveTool, v -> c.saveTool = v);
        toggle(right, y += 16, "Tylko widoczne", () -> c.onlyVisible, v -> c.onlyVisible = v);
        toggle(right, y += 16, "Obracaj kamerę", () -> c.rotate, v -> c.rotate = v);
        toggle(right, y += 16, "Od góry", () -> c.topDown, v -> c.topDown = v);
        toggle(right, y += 16, "Stop: pełny eq", () -> c.stopFull, v -> c.stopFull = v);
        toggle(right, y += 16, "Stop: obrażenia", () -> c.stopHurt, v -> c.stopHurt = v);
        toggle(right, y += 16, "Nie kop pod sobą", () -> c.noUnderFeet, v -> c.noUnderFeet = v);
        toggle(right, y += 16, "Omijaj lawę", () -> c.avoidLava, v -> c.avoidLava = v);
        Button[] delay = new Button[1];
        delay[0] = button(right, y += 16, 200, "Opóźnienie: " + c.delay, () -> {
            c.delay = (c.delay + 1) % 11;
            delay[0].setMessage(Component.literal("Opóźnienie: " + c.delay));
        });
        button(left, 210, 200, "Trzymany przedmiot -> różdżka", Kopacz::setWand);
        button(right, 218, 200, "START / STOP", () -> { onClose(); Miner.toggle(); });
        toggle(left, 228, "Chodzenie do bloków", () -> c.autoWalk, v -> c.autoWalk = v);
        refresh();
    }

    private Button button(int x, int y, int w, String label, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(x, y, w, 16).build());
    }

    private void toggle(int x, int y, String name, BooleanSupplier get, Consumer<Boolean> set) {
        Button[] b = new Button[1];
        b[0] = button(x, y, 200, name + ": " + (get.getAsBoolean() ? "TAK" : "NIE"), () -> {
            set.accept(!get.getAsBoolean());
            b[0].setMessage(Component.literal(name + ": " + (get.getAsBoolean() ? "TAK" : "NIE")));
        });
    }

    private void refresh() {
        found.clear();
        String q = query.toLowerCase(Locale.ROOT);
        for (Block block : BuiltInRegistries.BLOCK) {
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            if (id.contains(q) || block.getName().getString().toLowerCase(Locale.ROOT).contains(q)) found.add(id);
        }
        found.sort(Comparator.comparing((String id) -> !c.blocks.contains(id)));
        for (int i = 0; i < ROWS; i++) {
            int k = page * ROWS + i;
            boolean has = k < found.size();
            rows[i].visible = has;
            if (has) rows[i].setMessage(Component.literal(
                    (c.blocks.contains(found.get(k)) ? "[X] " : "[ ] ") + found.get(k).replace("minecraft:", "")));
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        g.drawCenteredString(font, "Kopacz - wybrane bloki: " + c.blocks.size(), width / 2, 8, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        Config.save();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
