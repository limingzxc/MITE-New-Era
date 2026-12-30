package com.github.limingzxc.mitenewera.player.action;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.github.limingzxc.mitenewera.network.PlayerStateSyncMessage;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class MovementEnergyRulesTest {

    @Test
    public void onlyEmptyEnergyScalesBothSpeedsIncludingCustomBases() {
        PlayerState player = PlayerState.createNewPlayer();
        for (int[] food : new int[][] { { 0, 1 }, { 1, 0 }, { 6, 6 }, { 0, 0 } }) {
            player.setFoodState(food[0], food[1], 0, 0, 0, 0);
            boolean empty = food[0] == 0 && food[1] == 0;
            assertEquals(!empty, player.hasFoodEnergy());
            assertEquals(empty ? .1875f : .25f, MovementEnergyRules.adjustSpeed(.25f, player.hasFoodEnergy()), 0);
            assertEquals(empty ? .015f : .02f, MovementEnergyRules.adjustSpeed(.02f, player.hasFoodEnergy()), 0);
        }
    }

    @Test
    public void serverModeAndFoodCrossTheWireWithoutChangingSavedState() {
        String previous = System.getProperty(FoodStatsBridge.ENABLE_PROPERTY);
        try {
            PlayerState server = PlayerState.createNewPlayer();
            PlayerState client = PlayerState.createNewPlayer();
            assertFalse(client.usesServerFoodEnergy());
            for (boolean enabled : new boolean[] { true, false }) {
                System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, Boolean.toString(enabled));
                for (int nutrition : new int[] { 1, 0, 2 }) {
                    server.setFoodState(0, nutrition, 0, 0, 0, 0);
                    ByteBuf buffer = Unpooled.buffer();
                    try {
                        PlayerStateSyncMessage.snapshot(42, -1, 3, 17, server)
                            .toBytes(buffer);
                        PlayerStateSyncMessage incoming = new PlayerStateSyncMessage();
                        incoming.fromBytes(buffer);
                        assertTrue(incoming.targets(42, -1));
                        assertEquals(3, incoming.generation());
                        assertEquals(17, incoming.sequence());
                        assertFalse(incoming.targets(42, 0));
                        assertFalse(incoming.targets(43, -1));
                        client.applySnapshot(incoming.getState());
                        assertEquals(enabled, client.usesServerFoodEnergy());
                        assertEquals(nutrition != 0, client.hasFoodEnergy());
                        assertEquals(server.toNBT(), client.toNBT());
                        assertFalse(
                            client.toNBT()
                                .hasKey("movementFoodBridge"));
                    } finally {
                        buffer.release();
                    }
                }
            }
        } finally {
            if (previous == null) System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
            else System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, previous);
        }
    }

    @Test
    public void malformedStateCannotEnableMovementOrPartiallyReplaceFood() {
        PlayerState client = PlayerState.createNewPlayer();
        NBTTagCompound invalid = client.toNBT();
        invalid.setBoolean("movementFoodBridge", true);
        invalid.removeTag("nutrition");
        assertThrows(IllegalArgumentException.class, () -> client.applySnapshot(invalid));
        assertFalse(client.usesServerFoodEnergy());
        assertTrue(client.hasFoodEnergy());
    }
}
