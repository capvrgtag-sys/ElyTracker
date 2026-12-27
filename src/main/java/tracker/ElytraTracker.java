package tracker;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public class ElytraTracker implements ClientModInitializer {
    // SDL-Scancode der Taste # auf der deutschen Tastatur
    private static final int HASH_KEY = 49;

    private final Map<UUID, BlockPos> known = new LinkedHashMap<>();
    private final Map<UUID, BlockPos> done = new LinkedHashMap<>();
    private KeyMapping menuKey;
    private int ticks;

    @Override
    public void onInitializeClient() {
        menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.elytratracker.menu", InputConstants.Type.KEYBOARD, HASH_KEY, KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft client) {
        if (client.level == null || client.player == null) {
            known.clear();
            done.clear();
            return;
        }
        while (menuKey.consumeClick()) {
            client.gui.setScreen(new Menu());
        }
        if (++ticks % 10 != 0 || client.level.dimension() != Level.END) return;

        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof ItemFrame frame) || !frame.getItem().is(Items.ELYTRA)) continue;

            UUID id = frame.getUUID();
            if (done.containsKey(id) || known.containsKey(id)) continue;
            BlockPos p = frame.blockPosition();
            known.put(id, p);
            client.player.sendSystemMessage(Component.literal("[Elytra Tracker] Endschiff gefunden: " + text(p)));
        }

        UUID target = nearest(client);
        if (target != null) {
            client.player.sendOverlayMessage(Component.literal("Elytra: " + text(known.get(target))));
        }
    }

    private UUID nearest(Minecraft client) {
        UUID result = null;
        double best = Double.MAX_VALUE;
        for (Map.Entry<UUID, BlockPos> entry : known.entrySet()) {
            BlockPos p = entry.getValue();
            double dx = p.getX() - client.player.getX();
            double dz = p.getZ() - client.player.getZ();
            if (dx * dx + dz * dz < best) {
                best = dx * dx + dz * dz;
                result = entry.getKey();
            }
        }
        return result;
    }

    private static String text(BlockPos p) {
        return "X " + p.getX() + " Y " + p.getY() + " Z " + p.getZ();
    }

    private class Menu extends Screen {
        Menu() {
            super(Component.literal("Elytra Tracker"));
        }

        @Override
        protected void init() {
            boolean inEnd = minecraft.level.dimension() == Level.END;
            UUID target = inEnd ? nearest(minecraft) : null;

            line(getTitle(), height / 2 - 50);
            String info = !inEnd ? "Geh ins End."
                    : target == null ? "Noch kein Endschiff geladen. Flieg weiter."
                    : "Nächstes Endschiff: " + text(known.get(target));
            line(Component.literal(info), height / 2 - 25);

            if (target != null) {
                addRenderableWidget(Button.builder(Component.literal("Found it"), button -> {
                    done.put(target, known.remove(target));
                    rebuildWidgets();
                }).bounds(width / 2 - 100, height / 2, 200, 20).build());
            }
            addRenderableWidget(Button.builder(Component.literal("Schließen"), button -> onClose())
                    .bounds(width / 2 - 100, height / 2 + 25, 200, 20).build());
        }

        private void line(Component content, int y) {
            StringWidget widget = new StringWidget(content, font);
            widget.setPosition(width / 2 - font.width(content) / 2, y);
            addRenderableWidget(widget);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
