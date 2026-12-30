package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.S23PacketBlockChange;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.harvest.EarlyHarvest;
import com.github.limingzxc.mitenewera.harvest.HarvestRules;
import com.github.limingzxc.mitenewera.harvest.HarvestRules.Preview;
import com.github.limingzxc.mitenewera.item.EarlyTool;
import com.github.limingzxc.mitenewera.player.action.ActionCosts;

@Mixin(ItemInWorldManager.class)
public abstract class MixinItemInWorldManager_EarlyHarvest {

    @Shadow
    public World theWorld;
    @Shadow
    public EntityPlayerMP thisPlayerMP;
    @Shadow
    private boolean isDestroyingBlock;
    @Shadow
    private boolean receivedFinishDiggingPacket;

    @Shadow
    public abstract boolean tryHarvestBlock(int x, int y, int z);

    @Unique
    private EarlyHarvest.Dig mitenewera$dig;
    @Unique
    private long mitenewera$lastHint = Long.MIN_VALUE;

    @Unique
    private void mitenewera$stop(boolean resend) {
        if (mitenewera$dig != null) mitenewera$dig.clear(thisPlayerMP, resend);
        mitenewera$dig = null;
    }

    @Inject(method = "onBlockClicked", at = @At("HEAD"), require = 1)
    private void mitenewera$start(int x, int y, int z, int side, CallbackInfo ci) {
        mitenewera$stop(false);
        if (EarlyHarvest.handles(theWorld.getBlock(x, y, z), thisPlayerMP, theWorld, x, y, z)) {
            isDestroyingBlock = false;
            receivedFinishDiggingPacket = false;
        }
    }

    // Only take over after Forge has accepted START. Canceled clicks never enter the progression loop.
    @Inject(method = "onBlockClicked", at = @At("RETURN"), require = 1)
    private void mitenewera$admit(int x, int y, int z, int side, CallbackInfo ci) {
        Block block = theWorld.getBlock(x, y, z);
        if (!isDestroyingBlock || !EarlyHarvest.handles(block, thisPlayerMP, theWorld, x, y, z)) return;
        isDestroyingBlock = false;
        Preview start = EarlyHarvest.preview(block, theWorld, x, y, z, thisPlayerMP);
        if (start.isAllowed()) {
            mitenewera$dig = new EarlyHarvest.Dig(thisPlayerMP, x, y, z, start);
        } else if (thisPlayerMP.playerNetServerHandler != null) {
            theWorld.destroyBlockInWorldPartially(thisPlayerMP.getEntityId(), x, y, z, -1);
            thisPlayerMP.playerNetServerHandler.sendPacket(new S23PacketBlockChange(x, y, z, theWorld));
            long now = theWorld.getTotalWorldTime();
            if (mitenewera$lastHint == Long.MIN_VALUE || now >= mitenewera$lastHint + 40) {
                thisPlayerMP.addChatMessage(
                    new ChatComponentTranslation(
                        "mne.mine." + start.getAdmission()
                            .name()));
                mitenewera$lastHint = now;
            }
        }
    }

    @Inject(method = "cancelDestroyingBlock", at = @At("HEAD"), require = 1)
    private void mitenewera$cancel(int x, int y, int z, CallbackInfo ci) {
        mitenewera$stop(false);
    }

    @Inject(method = "updateBlockRemoving", at = @At("HEAD"), require = 1)
    private void mitenewera$pulse(CallbackInfo ci) {
        EarlyHarvest.Dig dig = mitenewera$dig;
        if (dig == null) return;
        if (!dig.valid(thisPlayerMP)) {
            mitenewera$stop(true);
            return;
        }
        dig.pulse(thisPlayerMP);
        if (dig.ready()) {
            mitenewera$stop(false);
            tryHarvestBlock(dig.x, dig.y, dig.z);
        }
    }

    @Inject(method = "uncheckedTryHarvestBlock", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$finish(int x, int y, int z, CallbackInfo ci) {
        EarlyHarvest.Dig dig = mitenewera$dig;
        if (dig == null && !EarlyHarvest.handles(theWorld.getBlock(x, y, z), thisPlayerMP, theWorld, x, y, z)) return;
        ci.cancel();
        if (dig == null || !dig.matches(x, y, z) || !dig.valid(thisPlayerMP)) {
            mitenewera$stop(true);
            if (thisPlayerMP.playerNetServerHandler != null)
                thisPlayerMP.playerNetServerHandler.sendPacket(new S23PacketBlockChange(x, y, z, theWorld));
            return;
        }
        dig.requestFinish();
        if (dig.ready()) {
            mitenewera$stop(false);
            tryHarvestBlock(x, y, z);
        }
    }

    @Inject(method = "tryHarvestBlock", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$authorize(int x, int y, int z, CallbackInfoReturnable<Boolean> cir) {
        Block block = theWorld.getBlock(x, y, z);
        if (!EarlyHarvest.handles(block, thisPlayerMP, theWorld, x, y, z)) return;
        if (mitenewera$dig != null || !thisPlayerMP.isEntityAlive()
            || !EarlyHarvest.preview(block, theWorld, x, y, z, thisPlayerMP)
                .isAllowed())
            cir.setReturnValue(false);
    }

    // removeBlock is entered after Forge cancellation and item callbacks, and returns actual removal.
    @org.spongepowered.asm.mixin.injection.Redirect(
        method = "tryHarvestBlock",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/management/ItemInWorldManager;removeBlock(IIIZ)Z",
            remap = false),
        require = 1,
        allow = 1)
    private boolean mitenewera$commit(ItemInWorldManager manager, int x, int y, int z, boolean harvest) {
        Block block = theWorld.getBlock(x, y, z);
        if (!EarlyHarvest.handles(block, thisPlayerMP, theWorld, x, y, z)) return removeBlock(x, y, z, harvest);
        Preview preview = EarlyHarvest.preview(block, theWorld, x, y, z, thisPlayerMP);
        if (!preview.isAllowed()) return false;
        ItemStack held = thisPlayerMP.getHeldItem();
        int wear = HarvestRules.planCompletion(preview, true, true, true, false)
            .getRequestedItemDamage();
        if (!removeBlock(x, y, z, harvest)) return false;
        if (preview.getCalculatedProgress() >= 1f) ActionCosts.charge(
            thisPlayerMP,
            HarvestRules.planSurvivalUpdate(preview, true, true, true, false, true, 0)
                .getHunger());
        EarlyTool.wear(thisPlayerMP, held, wear);
        return true;
    }

    @Shadow(remap = false)
    protected abstract boolean removeBlock(int x, int y, int z, boolean harvest);
}
