package com.github.limingzxc.mitenewera.testing.pair;

import net.minecraft.client.Minecraft;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;

import com.github.limingzxc.mitenewera.client.kiln.KilnGui;
import com.github.limingzxc.mitenewera.production.kiln.KilnContainer;

/** Both clients must predict the same successful shift-click before one is corrected by the server. */
public final class PairKilnClient {

    private PairKilnClient() {}

    public static boolean ready(Minecraft mc) {
        return mc.currentScreen instanceof KilnGui && mc.thePlayer != null
            && PairKiln.view(mc.thePlayer, true)
            && PairKiln.inventory(mc.thePlayer, false);
    }

    public static void click(Minecraft mc) {
        if (!ready(mc)) throw new AssertionError("Lost the four-ingot offer before clicking");
        int window = mc.thePlayer.openContainer.windowId;
        ItemStack predicted = mc.playerController.windowClick(window, 2, 0, 1, mc.thePlayer);
        if (!ItemStack.areItemStacksEqual(predicted, PairKiln.batch()) || !settled(mc, true)) {
            throw new AssertionError("Expected a local four-ingot shift-click prediction");
        }
    }

    public static boolean settled(Minecraft mc, boolean won) {
        return mc.currentScreen instanceof KilnGui && PairKiln.inventory(mc.thePlayer, won)
            && PairKiln.view(mc.thePlayer, false);
    }

    static boolean load(Minecraft mc, boolean a, boolean won) {
        Container window = mc.thePlayer.openContainer;
        if (!(mc.currentScreen instanceof KilnGui) || !(window instanceof KilnContainer)) return false;
        if (a) {
            KilnContainer kiln = (KilnContainer) window;
            return PairKiln.inventory(mc.thePlayer, won) && kiln.flameHeight() > 0
                && kiln.arrowWidth() > 0
                && matches(kiln, 0, PairKiln.clay())
                && matches(kiln, 1, null)
                && matches(kiln, 2, null);
        }
        if (!PairKiln.view(mc.thePlayer, false) || !matches(window, 3, PairKiln.clay())
            || !matches(window, 4, PairKiln.charcoal())) return false;
        shift(mc, 3, PairKiln.clay());
        shift(mc, 4, PairKiln.charcoal());
        if (!PairKiln.inventory(mc.thePlayer, won) || !matches(window, 0, PairKiln.clay())
            || !matches(window, 1, PairKiln.charcoal())
            || !matches(window, 2, null))
            throw new AssertionError("Clay or charcoal prediction changed the wrong slots");
        return true;
    }

    static boolean offered(Minecraft mc, boolean won) {
        if (mc.currentScreen instanceof KilnGui && !mc.thePlayer.openContainer.canInteractWith(mc.thePlayer))
            throw new AssertionError("Lit transition invalidated open kiln");
        return mc.currentScreen instanceof KilnGui && PairKiln.view(mc.thePlayer, PairKiln.bricks())
            && PairKiln.inventory(mc.thePlayer, won);
    }

    static boolean take(Minecraft mc, boolean a, boolean won) {
        if (a ? !settled(mc, won) : !offered(mc, won)) return false;
        shift(mc, 2, a ? null : PairKiln.bricks());
        if (!PairKiln.view(mc.thePlayer, false) || !PairKiln.inventory(mc.thePlayer, won, !a))
            throw new AssertionError("Unexpected brick pickup prediction");
        return true;
    }

    private static boolean matches(Container window, int slot, ItemStack expected) {
        return ItemStack.areItemStacksEqual(
            window.getSlot(slot)
                .getStack(),
            expected);
    }

    private static void shift(Minecraft mc, int slot, ItemStack expected) {
        int window = mc.thePlayer.openContainer.windowId;
        ItemStack predicted = mc.playerController.windowClick(window, slot, 0, 1, mc.thePlayer);
        if (!ItemStack.areItemStacksEqual(predicted, expected))
            throw new AssertionError("Unexpected predicted transfer from slot " + slot);
    }
}
