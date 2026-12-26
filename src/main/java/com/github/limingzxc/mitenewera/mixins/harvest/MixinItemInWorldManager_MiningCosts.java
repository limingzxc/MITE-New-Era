package com.github.limingzxc.mitenewera.mixins.harvest;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.harvest.MiningCostSession;

/** C03-03. Observe actual server progress, including the pending-finish branch, separately from speed queries. */
@Mixin(ItemInWorldManager.class)
public abstract class MixinItemInWorldManager_MiningCosts {

    @Shadow
    private int curblockDamage;
    @Shadow
    private int initialDamage;
    @Shadow
    private int initialBlockDamage;
    @Shadow
    private boolean receivedFinishDiggingPacket;

    @Unique
    private MiningCostSession mitenewera$dig;

    @Inject(
        method = "onBlockClicked(IIII)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;destroyBlockInWorldPartially(IIIII)V"),
        require = 1,
        allow = 1)
    private void mitenewera$beginDig(int x, int y, int z, int side, CallbackInfo callback) {
        mitenewera$dig = MiningCostSession.begin((ItemInWorldManager) (Object) this, x, y, z);
    }

    @Inject(method = "cancelDestroyingBlock(III)V", at = @At("HEAD"), require = 1, allow = 1)
    private void mitenewera$cancelDig(int x, int y, int z, CallbackInfo callback) {
        mitenewera$dig = null;
    }

    @Redirect(
        method = "updateBlockRemoving()V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/Block;getPlayerRelativeBlockHardness(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)F"),
        require = 2,
        allow = 2)
    private float mitenewera$progress(Block block, EntityPlayer player, World world, int x, int y, int z) {
        float progress = block.getPlayerRelativeBlockHardness(player, world, x, y, z);
        if (mitenewera$dig != null) {
            // Mirror both Forge branches, including the initial click. A late finish packet must not
            // keep charging once the server has reached full progress. Forge still owns removal.
            int start = receivedFinishDiggingPacket ? initialBlockDamage : initialDamage;
            float total = progress * (curblockDamage - start + 1);
            mitenewera$dig = mitenewera$dig
                .advance((ItemInWorldManager) (Object) this, block, world, x, y, z, progress);
            if (total >= 1.0F) mitenewera$dig = null;
        }
        return progress;
    }

    @Redirect(
        method = "onBlockClicked(IIII)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/management/ItemInWorldManager;tryHarvestBlock(III)Z",
            ordinal = 1),
        require = 1,
        allow = 1)
    private boolean mitenewera$instant(ItemInWorldManager manager, int x, int y, int z) {
        mitenewera$dig = null;
        return MiningCostSession.tryInstant(manager, x, y, z);
    }
}
