package com.github.limingzxc.mitenewera.testing.pair;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;

import com.github.limingzxc.mitenewera.client.crafting.TrialWorkbenchGui;
import com.github.limingzxc.mitenewera.testing.pair.PairSession.Step;

/** Use the actual window transaction path. No direct writes to the client inventory. */
final class PairRepairClient {

    private PairRepairClient() {}

    static boolean observe(Minecraft mc, Step step, boolean a, boolean won) {
        EntityPlayer player = mc.thePlayer;
        if (!(mc.currentScreen instanceof TrialWorkbenchGui)) return false;
        int id = player.openContainer.windowId;
        if (a) {
            if (!PairRepair.empty(player) || !PairKiln.inventory(player, won)) return false;
        } else {
            switch (step) {
                case BENCH:
                    if (!PairRepair.empty(player) || !PairRepair.supplied(player)) return false;
                    // Player inventory 9, 10 map to window slots 10, 11. Use opposite grid corners.
                    for (int slot : new int[] { 10, 1, 11, 9 }) mc.playerController.windowClick(id, slot, 0, 0, player);
                    mc.playerController.windowClick(id, 0, 0, 1, player);
                    if (!PairKiln.inventory(player, won, true))
                        throw new AssertionError("Predicted early repair output");
                    break;
                case PREVIEW:
                    if (!PairRepair.preview(player, false, won)) return false;
                    mc.playerController.windowClick(id, 0, 0, 0, player);
                    break;
                case WORK:
                    if (!PairRepair.preview(player, true, won)) return false;
                    break;
                case REPAIR:
                    if (!PairRepair.empty(player) || !PairRepair.saved(player, false, won, false)) return false;
                    break;
                default:
                    throw new AssertionError(step);
            }
        }
        if (step == Step.REPAIR) mc.thePlayer.closeScreen();
        return true;
    }

    static String detail(Step step) {
        switch (step) {
            case BENCH:
                return "Shift-clicked preview";
            case PREVIEW:
                return "3800 + 3000 still in grid, preview 2000, requested repair";
            case WORK:
                return "174 tick order progressing, no early output";
            case REPAIR:
                return "One pickaxe damage 2000, grid empty";
            default:
                throw new AssertionError(step);
        }
    }
}
