package com.github.limingzxc.mitenewera.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.lang.reflect.Constructor;

import org.junit.Test;

import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;

/** Checks the handler classes SimpleNetworkWrapper instantiates on each physical side. */
public class PlayerStateNetworkRegistrationTest {

    @Test
    public void bothDirectionMessagesHaveStableDistinctDiscriminators() throws Exception {
        assertEquals(0, readId("SYNC_SNAPSHOT"));
        assertEquals(1, readId("REQUEST_SNAPSHOT"));
    }

    @Test
    public void allSideHandlersArePublicAndInstantiable() throws Exception {
        assertHandler(PlayerStateNetwork.SnapshotRequestHandler.class);
        assertHandler(PlayerStateNetwork.RejectClientStateWriteHandler.class);
        assertHandler(PlayerStateNetwork.RejectServerSnapshotRequestHandler.class);
    }

    private static int readId(String fieldName) throws Exception {
        java.lang.reflect.Field field = PlayerStateNetwork.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        return field.getInt(null);
    }

    private static void assertHandler(Class<? extends IMessageHandler<?, ?>> type) throws Exception {
        Constructor<? extends IMessageHandler<?, ?>> constructor = type.getConstructor();
        assertNotNull(constructor.newInstance());
    }
}
