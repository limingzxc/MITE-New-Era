package com.github.limingzxc.mitenewera.player;

import static org.junit.Assert.assertEquals;

import java.util.HashMap;

import net.minecraft.entity.player.EntityPlayer;

import org.junit.Test;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.mixins.player.EntityExtendedPropertiesAccess;
import com.github.limingzxc.mitenewera.mixins.player.MixinEntityPlayer_StateClone;

/** Guards the narrow mandatory clone patch contract; actual order and ownership are host assertions. */
public class PlayerClonePatchContractTest {

    @Test
    public void onlyTheForgePropertyAssignmentIsRedirectedAndItsAddedFieldIsNotRemapped() throws Exception {
        Redirect redirect = MixinEntityPlayer_StateClone.class
            .getDeclaredMethod("mitenewera$detachMiteCloneProperty", EntityPlayer.class, HashMap.class)
            .getAnnotation(Redirect.class);
        assertEquals(1, redirect.require());
        assertEquals("clonePlayer", redirect.method()[0]);
        assertEquals(
            "FIELD",
            redirect.at()
                .value());
        assertEquals(
            Opcodes.PUTFIELD,
            redirect.at()
                .opcode());
        assertEquals(
            "Lnet/minecraft/entity/player/EntityPlayer;extendedProperties:Ljava/util/HashMap;",
            redirect.at()
                .target());
        assertEquals(
            false,
            redirect.at()
                .remap());
        Accessor accessor = EntityExtendedPropertiesAccess.class
            .getDeclaredMethod("mitenewera$replaceExtendedProperties", HashMap.class)
            .getAnnotation(Accessor.class);
        assertEquals("extendedProperties", accessor.value());
        assertEquals(false, accessor.remap());
    }

    @Test
    public void capacityPreparationAndProjectionCompletionAreRequiredAtTheRealCloneBoundaries() throws Exception {
        Inject head = MixinEntityPlayer_StateClone.class
            .getDeclaredMethod("mitenewera$prepareCloneCapacity", EntityPlayer.class, boolean.class, CallbackInfo.class)
            .getAnnotation(Inject.class);
        Inject finish = MixinEntityPlayer_StateClone.class
            .getDeclaredMethod(
                "mitenewera$finishCloneProjection",
                EntityPlayer.class,
                boolean.class,
                CallbackInfo.class)
            .getAnnotation(Inject.class);
        assertEquals(1, head.require());
        assertEquals("HEAD", head.at()[0].value());
        assertEquals(1, finish.require());
        assertEquals("RETURN", finish.at()[0].value());
    }
}
