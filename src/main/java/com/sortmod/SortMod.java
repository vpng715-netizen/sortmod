package com.sortmod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import com.sortmod.mixin.HandledScreenAccessor;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.HopperScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ShulkerBoxScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class SortMod implements ClientModInitializer {
    private static final Identifier TEX = new Identifier("sortmod", "textures/gui/buttons.png");

    @Override
    public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof HandledScreen<?> hs)) return;

            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> {
                for (boolean container : new boolean[]{true, false}) {
                    int[] r = buttonRect(hs, container);
                    if (r == null) continue;
                    boolean hover = mx >= r[0] && mx < r[0] + 10 && my >= r[1] && my < r[1] + 10;
                    ctx.drawTexture(TEX, r[0], r[1], 10, hover ? 10 : 0, 10, 10, 256, 256);
                    if (hover) ctx.drawTooltip(client.textRenderer,
                            Text.literal(container ? "Sort rương" : "Sort túi đồ"), mx, my);
                }
            });

            ScreenMouseEvents.allowMouseClick(screen).register((s, mx, my, btn) -> {
                if (btn != 0) return true;
                for (boolean container : new boolean[]{true, false}) {
                    int[] r = buttonRect(hs, container);
                    if (r != null && mx >= r[0] && mx < r[0] + 10 && my >= r[1] && my < r[1] + 10) {
                        sort(hs, container);
                        return false;
                    }
                }
                return true;
            });

        });
    }

    private static int[] buttonRect(HandledScreen<?> hs, boolean container) {
        ScreenHandler h = hs.getScreenHandler();
        if (container && !isContainerHandler(h)) return null;
        int minY = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        boolean any = false;
        for (Slot s : h.slots) {
            boolean ok = container ? !(s.inventory instanceof PlayerInventory) : isPlayerMain(s);
            if (!ok) continue;
            any = true;
            minY = Math.min(minY, s.y);
            maxX = Math.max(maxX, s.x);
        }
        if (!any) return null;
        HandledScreenAccessor a = (HandledScreenAccessor) hs;
        return new int[]{a.sortmod_getX() + maxX + 16 - 10, a.sortmod_getY() + minY - 12};
    }

    private static boolean isContainerHandler(ScreenHandler h) {
        return h instanceof GenericContainerScreenHandler
                || h instanceof ShulkerBoxScreenHandler
                || h instanceof HopperScreenHandler;
    }

    private static boolean isPlayerMain(Slot s) {
        return s.inventory instanceof PlayerInventory && s.getIndex() >= 9 && s.getIndex() < 36;
    }

    private static int clicks;

    private static void say(MinecraftClient mc, String m) {
        if (mc.player != null) mc.player.sendMessage(Text.literal("[SortMod] " + m), true);
    }

    static void sort(HandledScreen<?> hs, boolean container) {
        MinecraftClient mc = MinecraftClient.getInstance();
        try {
            clicks = 0;
            sortInner(hs, container, mc);
            say(mc, "xong, click=" + clicks);
        } catch (Throwable t) {
            say(mc, "LOI: " + t);
            t.printStackTrace();
        }
    }

    static void sortInner(HandledScreen<?> hs, boolean container, MinecraftClient mc) {
        if (hs instanceof net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen) { CreativeSort.run(mc, container); return; }
        if (mc.player == null || mc.interactionManager == null) { say(mc, "khong co player"); return; }
        ScreenHandler h = hs.getScreenHandler();
        if (!h.getCursorStack().isEmpty()) { say(mc, "dang cam do tren chuot"); return; }

        List<Slot> slots = new ArrayList<>();
        for (Slot s : h.slots) {
            if (container) {
                if (!(s.inventory instanceof PlayerInventory) && isContainerHandler(h)) slots.add(s);
            } else if (isPlayerMain(s)) {
                slots.add(s);
            }
        }
        if (slots.size() < 2) { say(mc, "it o: " + slots.size()); return; }

        for (int i = 0; i < slots.size(); i++) {
            Slot a = slots.get(i);
            for (int j = i + 1; j < slots.size(); j++) {
                ItemStack sa = a.getStack();
                if (sa.isEmpty() || sa.getCount() >= sa.getMaxCount()) break;
                Slot b = slots.get(j);
                ItemStack sb = b.getStack();
                if (sb.isEmpty() || !ItemStack.canCombine(sa, sb)) continue;
                click(mc, h, b);
                click(mc, h, a);
                if (!h.getCursorStack().isEmpty()) click(mc, h, b);
            }
        }

        Comparator<ItemStack> cmp = SortMod::compare;
        for (int k = 0; k < slots.size() - 1; k++) {
            int m = k;
            for (int j = k + 1; j < slots.size(); j++) {
                if (cmp.compare(slots.get(j).getStack(), slots.get(m).getStack()) < 0) m = j;
            }
            if (m == k) continue;
            Slot a = slots.get(k), b = slots.get(m);
            if (cmp.compare(a.getStack(), b.getStack()) == 0) continue;
            click(mc, h, b);
            click(mc, h, a);
            if (!h.getCursorStack().isEmpty()) click(mc, h, b);
        }
    }

    static int compare(ItemStack x, ItemStack y) {
        if (x.isEmpty() && y.isEmpty()) return 0;
        if (x.isEmpty()) return 1;
        if (y.isEmpty()) return -1;
        int c = Registries.ITEM.getId(x.getItem()).toString().compareTo(Registries.ITEM.getId(y.getItem()).toString());
        if (c != 0) return c;
        c = x.getName().getString().compareTo(y.getName().getString());
        if (c != 0) return c;
        return Integer.compare(y.getCount(), x.getCount());
    }

    private static void click(MinecraftClient mc, ScreenHandler h, Slot s) {
        clicks++;
        mc.interactionManager.clickSlot(h.syncId, s.id, 0, SlotActionType.PICKUP, mc.player);
    }
}
