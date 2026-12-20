package com.example.axemace;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import org.lwjgl.glfw.GLFW;

public class AxeMaceClient implements ClientModInitializer {
    private static KeyBinding comboKey;

    // 0 = idle, 1 = axe hit pending, 2 = mace hit pending
    private int stage = 0;
    private int delay = 0;
    private int originalSlot = -1;
    private int maceSlot = -1;
    private Entity target = null;

    @Override
    public void onInitializeClient() {
        comboKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.axemace.combo",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                KeyBinding.Category.create(Identifier.of("axemace", "main"))
        ));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        if (player == null || mc.interactionManager == null || mc.currentScreen != null) {
            stage = 0;
            return;
        }

        if (stage == 0) {
            while (comboKey.wasPressed()) {
                startCombo(mc, player);
            }
            return;
        }

        if (delay > 0) { delay--; return; }

        if (target == null || !target.isAlive()) { finish(player); return; }

        if (stage == 1) {
            // Axe is selected now: swing it, then switch to mace next tick
            attack(mc, player, target);
            player.getInventory().setSelectedSlot(maceSlot);
            stage = 2;
            delay = 1;
        } else if (stage == 2) {
            attack(mc, player, target);
            finish(player);
        }
    }

    private void startCombo(MinecraftClient mc, ClientPlayerEntity player) {
        HitResult hit = mc.crosshairTarget;
        if (!(hit instanceof EntityHitResult ehr)) {
            player.sendMessage(Text.literal("Axe/Mace combo: not looking at an entity"), true);
            return;
        }
        int axe = -1, mace = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack s = player.getInventory().getStack(i);
            if (axe == -1 && s.isIn(ItemTags.AXES)) axe = i;
            if (mace == -1 && s.isOf(Items.MACE)) mace = i;
        }
        if (axe == -1 || mace == -1) {
            player.sendMessage(Text.literal("Axe/Mace combo: need an axe and a mace in your hotbar"), true);
            return;
        }
        target = ehr.getEntity();
        originalSlot = player.getInventory().getSelectedSlot();
        maceSlot = mace;
        player.getInventory().setSelectedSlot(axe);
        stage = 1;
        delay = 1; // wait one tick so the server knows the axe is selected
    }

    private void attack(MinecraftClient mc, ClientPlayerEntity player, Entity e) {
        mc.interactionManager.attackEntity(player, e);
        player.swingHand(Hand.MAIN_HAND);
    }

    private void finish(ClientPlayerEntity player) {
        stage = 0;
        target = null;
        // Stay on the mace. To switch back to your original slot instead, uncomment:
        // if (originalSlot >= 0) player.getInventory().setSelectedSlot(originalSlot);
    }
}
