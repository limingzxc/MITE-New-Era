package com.github.limingzxc.mitenewera.item.damage;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.stats.StatList;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerDestroyItemEvent;

import com.github.limingzxc.mitenewera.item.HighDurabilityDamageNbt;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.ItemState;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.MaterialFacts;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.OwnerFacts;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.Result;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.SourceFacts;

/** A synchronous, single-use wear request bound to the exact live slot and stack. */
public final class CopperWear {

    static final SourceFacts TOOL_USE = new SourceFacts(false, false, false, false);
    private static MinecraftServer activeServer;
    private static volatile Thread serverThread;

    public static void serverStarting(MinecraftServer server) {
        activeServer = server;
        serverThread = Thread.currentThread();
    }

    public static void serverStopped() {
        serverThread = null;
        activeServer = null;
        CopperToolEvents.clearDeadlines();
        CopperMining.clear();
    }

    static boolean onServerThread() {
        return Thread.currentThread() == serverThread;
    }

    private final EntityLivingBase owner;
    private final EntityPlayerMP player;
    private final WorldServer world;
    private final long tick;
    private final ItemStack stack;
    private final ItemStack snapshot;
    private final int slot;
    private final int selectedSlot;
    private final boolean creative;
    private final int amount;
    private final SourceFacts source;
    private final MaterialFacts material;
    private final boolean accelerated;
    private boolean consumed;

    private CopperWear(EntityLivingBase owner, ItemStack stack, int slot, int amount, SourceFacts source,
        boolean susceptible, boolean accelerated) {
        this.owner = owner;
        this.player = owner instanceof EntityPlayerMP ? (EntityPlayerMP) owner : null;
        this.world = (WorldServer) owner.worldObj;
        this.tick = world.getTotalWorldTime();
        this.stack = stack;
        this.snapshot = stack.copy();
        this.slot = slot;
        this.selectedSlot = player == null ? -1 : player.inventory.currentItem;
        this.creative = player != null && player.capabilities.isCreativeMode;
        this.amount = amount;
        this.source = source;
        this.material = new MaterialFacts(susceptible, false, true);
        this.accelerated = accelerated;
    }

    /** Ordinary use and native damageItem already express the request in internal points. */
    public static Result apply(ItemStack stack, int amount, EntityLivingBase owner) {
        CopperWear request = prepare(stack, amount, owner, TOOL_USE, true, false);
        return request == null ? null : request.commit();
    }

    /** Internal source adapter. No automatic environmental susceptibility or curse mapping is assumed. */
    static CopperWear prepare(ItemStack stack, int amount, EntityLivingBase owner, SourceFacts source,
        boolean susceptible, boolean accelerated) {
        if (source == null || !validOwner(owner) || !usable(stack)) return null;
        int slot = findSlot(owner, stack);
        return slot < 0 ? null : new CopperWear(owner, stack, slot, amount, source, susceptible, accelerated);
    }

    static boolean usable(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof CopperPickaxeItem) || !stack.isItemStackDamageable())
            return false;
        NBTTagCompound nbt = stack.getTagCompound();
        String key = HighDurabilityDamageNbt.REAL_DAMAGE_KEY;
        if (nbt != null && nbt.hasKey(key) && (!nbt.hasKey(key, 3) || nbt.getInteger(key) < 0)) return false;
        return CopperWearPolicy.isLive(stack.stackSize, stack.getItemDamage());
    }

    static boolean validHand(EntityPlayerMP player, ItemStack stack) {
        return validOwner(player) && usable(stack) && findSlot(player, stack) == player.inventory.currentItem;
    }

    private static boolean validOwner(EntityLivingBase owner) {
        if (!onServerThread() || owner == null
            || !(owner.worldObj instanceof WorldServer)
            || owner.worldObj.isRemote
            || owner.isDead
            || !owner.isEntityAlive()) return false;
        MinecraftServer server = ((WorldServer) owner.worldObj).func_73046_m();
        if (server == null || server != activeServer || server != MinecraftServer.getServer()) return false;
        if (!(owner instanceof EntityPlayerMP)) return owner instanceof EntityLiving;
        EntityPlayerMP player = (EntityPlayerMP) owner;
        return player.mcServer == server && player.getServerForPlayer() == owner.worldObj
            && player.inventory != null
            && player.inventory.player == player
            && player.capabilities != null
            && player.inventory.currentItem >= 0
            && player.inventory.currentItem < InventoryPlayer.getHotbarSize();
    }

    private static int findSlot(EntityLivingBase owner, ItemStack stack) {
        InventoryPlayer inventory = owner instanceof EntityPlayerMP ? ((EntityPlayerMP) owner).inventory : null;
        int size = inventory == null ? owner.getLastActiveItems().length : inventory.getSizeInventory();
        int found = -1;
        for (int i = 0; i < size; i++) {
            ItemStack entry = inventory == null ? owner.getEquipmentInSlot(i) : inventory.getStackInSlot(i);
            if (entry != stack) continue;
            if (found >= 0) return -1;
            found = i;
        }
        return found;
    }

    private boolean current() {
        return validOwner(owner) && owner.worldObj == world
            && world.getTotalWorldTime() == tick
            && (player == null
                || (player.inventory.currentItem == selectedSlot && player.capabilities.isCreativeMode == creative))
            && findSlot(owner, stack) == slot
            && ItemStack.areItemStacksEqual(stack, snapshot);
    }

    Result commit() {
        return commit(
            () -> owner.getRNG()
                .nextFloat());
    }

    /** Reject stale and replayed commands without redrawing, including a previously resisted hit. */
    Result commit(ItemDamageRules.RandomSource random) {
        if (consumed || !current()) return null;
        consumed = true;
        int level = EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack);
        ItemState state = new ItemState(
            stack.getMaxDamage(),
            stack.getItemDamage(),
            stack.stackSize,
            CopperWearPolicy.unbreakingFraction(level));
        boolean worn = player == null ? slot > 0 : slot >= player.inventory.mainInventory.length;
        OwnerFacts facts = new OwnerFacts(player != null, creative, worn, slot == selectedSlot, accelerated);
        Result result = ItemDamageRules.evaluate(state, amount, source, material, facts, random);
        if (!current()) return null;
        if (!result.lostDurability()) return result;
        if (result.isDestroyed()) {
            destroy(result);
        } else {
            stack.setItemDamage(result.getDamage());
            if (player != null) player.inventory.markDirty();
        }
        return result;
    }

    private void destroy(Result result) {
        stack.stackSize = result.getOriginalItemsRemaining();
        if (player == null) {
            owner.setCurrentItemOrArmor(slot, null);
        } else {
            // No residue is defined for the current copper content. Never invent a replacement item.
            player.inventory.setInventorySlotContents(slot, null);
            player.inventory.markDirty();
            int delay = result.pickupBlockMillisAfterConversion(player.getHeldItem() == null);
            CopperToolEvents.delayPickup(player, delay, System.nanoTime());
            player.addStat(StatList.objectBreakStats[Item.getIdFromItem(stack.getItem())], 1);
        }
        owner.renderBrokenItemStack(snapshot);
        if (result.requiresHeldResidueLookup()) {
            MinecraftForge.EVENT_BUS.post(new PlayerDestroyItemEvent(player, snapshot));
        }
    }
}
