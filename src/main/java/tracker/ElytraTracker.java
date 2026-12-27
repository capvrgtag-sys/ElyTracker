package tracker;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public class ElytraTracker implements ClientModInitializer {
    private final Set<UUID> reported = new HashSet<>();
    private Object lastLevel;
    private int ticks;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft client) {
        if (client.level == null || client.player == null) {
            lastLevel = null;
            reported.clear();
            return;
        }
        if (client.level != lastLevel) {
            lastLevel = client.level;
            reported.clear();
        }
        // zweimal pro Sekunde reicht
        if (++ticks % 10 != 0 || client.level.dimension() != Level.END) return;

        ItemFrame nearest = null;
        double best = Double.MAX_VALUE;

        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof ItemFrame frame) || !frame.getItem().is(Items.ELYTRA)) continue;

            if (reported.add(frame.getUUID())) {
                BlockPos p = frame.blockPosition();
                client.player.sendSystemMessage(Component.literal(
                        "[Elytra Tracker] Endschiff gefunden: X " + p.getX() + " Y " + p.getY() + " Z " + p.getZ()));
            }
            double distance = client.player.distanceTo(frame);
            if (distance < best) {
                best = distance;
                nearest = frame;
            }
        }

        if (nearest != null) {
            BlockPos p = nearest.blockPosition();
            client.player.sendOverlayMessage(Component.literal(
                    "Elytra: " + p.getX() + " " + p.getY() + " " + p.getZ() + " (" + Math.round(best) + " m)"));
        }
    }
}
