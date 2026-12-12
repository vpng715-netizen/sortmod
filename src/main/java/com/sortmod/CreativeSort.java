package com.sortmod;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class CreativeSort {
    static void run(MinecraftClient mc, boolean container) {
        if (container || mc.player == null || mc.interactionManager == null) return;
        PlayerInventory inv = mc.player.getInventory();
        List<ItemStack> list = new ArrayList<>();
        for (int i = 9; i < 36; i++) {
            ItemStack s = inv.getStack(i);
            if (s.isEmpty()) continue;
            ItemStack c = s.copy();
            for (ItemStack o : list) {
                if (ItemStack.canCombine(o, c) && o.getCount() < o.getMaxCount()) {
                    int mv = Math.min(c.getCount(), o.getMaxCount() - o.getCount());
                    o.increment(mv);
                    c.decrement(mv);
                    if (c.isEmpty()) break;
                }
            }
            if (!c.isEmpty()) list.add(c);
        }
        list.sort(SortMod::compare);
        for (int i = 9; i < 36; i++) {
            ItemStack st = (i - 9) < list.size() ? list.get(i - 9) : ItemStack.EMPTY;
            mc.interactionManager.clickCreativeStack(st.copy(), i);
        }
        mc.player.sendMessage(Text.literal("[SortMod] creative xong"), true);
    }
}
