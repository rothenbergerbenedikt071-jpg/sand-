package de.sandfarm;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.lwjgl.glfw.GLFW;

public class SandFarm implements ClientModInitializer {
    private static final double PLAYER_RADIUS = 40; // Spieler näher als das -> /rtp
    private static final String RTP_COMMAND = "rtp"; // ohne "/", z.B. "rtp world"

    private boolean active = false;

    @Override
    public void onInitializeClient() {
        KeyBinding key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Sand Farm an/aus", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F6, KeyBinding.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.wasPressed()) {
                setActive(client, !active);
            }
            if (active) tick(client);
        });
    }

    private void setActive(MinecraftClient client, boolean value) {
        active = value;
        client.options.attackKey.setPressed(false);
        if (client.player != null) {
            client.player.sendMessage(Text.literal("Sand Farm: " + (value ? "AN" : "AUS")), true);
        }
    }

    private void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            setActive(client, false);
            return;
        }

        for (PlayerEntity other : client.world.getPlayers()) {
            if (other != client.player && !other.isSpectator()
                    && client.player.squaredDistanceTo(other) < PLAYER_RADIUS * PLAYER_RADIUS) {
                client.player.networkHandler.sendChatCommand(RTP_COMMAND);
                setActive(client, false);
                return;
            }
        }

        if (client.currentScreen != null) return;

        Vec3d eye = client.player.getEyePos();
        double reach = client.player.getBlockInteractionRange();
        BlockPos feet = client.player.getBlockPos();

        for (BlockPos pos : BlockPos.iterateOutwards(feet, 4, 4, 4)) {
            var state = client.world.getBlockState(pos);
            if (!state.isOf(Blocks.SAND) && !state.isOf(Blocks.RED_SAND)) continue;
            // nicht unter den eigenen Füßen graben
            if (pos.getX() == feet.getX() && pos.getZ() == feet.getZ() && pos.getY() < feet.getY()) continue;

            Vec3d target = Vec3d.ofCenter(pos);
            if (eye.distanceTo(target) > reach) continue;

            BlockHitResult hit = client.world.raycast(new RaycastContext(eye, target,
                    RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, client.player));
            if (!hit.getBlockPos().equals(pos)) continue;

            Vec3d d = target.subtract(eye);
            client.player.setYaw((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
            client.player.setPitch((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
            client.options.attackKey.setPressed(true);
            return;
        }
        client.options.attackKey.setPressed(false);
    }
}
