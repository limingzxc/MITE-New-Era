package com.github.limingzxc.mitenewera.item.damage;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.block.Block;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent.HarvestDropsEvent;

import com.github.limingzxc.mitenewera.harvest.HarvestHostAdapter;
import com.github.limingzxc.mitenewera.harvest.HarvestRules;
import com.github.limingzxc.mitenewera.harvest.OreBlocks;
import com.github.limingzxc.mitenewera.harvest.OreHardness;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodMetabolismRules;

import cpw.mods.fml.common.eventhandler.Event;

/** Server-only tracking. Values retain neither the player nor its world after a cancelled dig. */
final class CopperMining {

    private static final Map<EntityPlayer, CopperMining> ACTIVE = new WeakHashMap<>();

    private final int dimension;
    private final int x, y, z, meta, slot;
    private final Block block;
    private final ItemStack held;
    private final ItemStack snapshot;
    private long completionTick;
    private int pendingDamage;

    private CopperMining(EntityPlayer player, int x, int y, int z) {
        dimension = player.dimension;
        this.x = x;
        this.y = y;
        this.z = z;
        block = player.worldObj.getBlock(x, y, z);
        meta = player.worldObj.getBlockMetadata(x, y, z);
        slot = player.inventory.currentItem;
        held = player.getHeldItem();
        snapshot = held.copy();
    }

    static void clear() {
        ACTIVE.clear();
    }

    private boolean matches(EntityPlayer player, int x, int y, int z, Block block, int meta) {
        return dimension == player.dimension && this.x == x
            && this.y == y
            && this.z == z
            && this.block == block
            && this.meta == meta
            && slot == player.inventory.currentItem
            && held == player.getHeldItem()
            && ItemStack.areItemStacksEqual(held, snapshot);
    }

    private boolean matchesLive(EntityPlayer player, int x, int y, int z) {
        World world = player.worldObj;
        return matches(player, x, y, z, world.getBlock(x, y, z), world.getBlockMetadata(x, y, z));
    }

    private static HarvestRules.Target target(ItemStack stack, Block block, int meta) {
        OreHardness ore = OreBlocks.get(block);
        if (ore == null || !ore.supportsMetadata(meta)
            || !"pickaxe".equals(block.getHarvestTool(meta))
            || block.getHarvestLevel(meta) != ore.target.getMinimumHarvestLevel()
            || !CopperWearPolicy.PICKAXE.isEffective(ore.target)
            || !CopperWear.usable(stack)) return null;
        return ore.target;
    }

    static float strength(ItemStack stack, Block block, int meta) {
        HarvestRules.Target target = target(stack, block, meta);
        return target == null ? 0f : CopperWearPolicy.PICKAXE.getStrength(target);
    }

    private static boolean energized(EntityPlayer player) {
        PlayerState state = PlayerStateModule.get(player);
        return state != null && state.getOwner() == player
            && FoodMetabolismRules.hasFoodEnergy(state.getSatiation(), state.getNutrition());
    }

    private static boolean allowBreak(EntityPlayer player, ItemStack stack, int x, int y, int z) {
        if (player == null || player.worldObj == null || !player.isEntityAlive() || player.getHeldItem() != stack)
            return false;
        World world = player.worldObj;
        if (!world.blockExists(x, y, z)) return false;
        Block block = world.getBlock(x, y, z);
        HarvestRules.Target target = target(stack, block, world.getBlockMetadata(x, y, z));
        if (target == null || block.getBlockHardness(world, x, y, z) != target.getHardness()) return false;
        if (!world.isRemote
            && (!(player instanceof EntityPlayerMP) || !CopperWear.validHand((EntityPlayerMP) player, stack)))
            return false;
        if (player.capabilities.isCreativeMode) return true;
        int efficiency = EnchantmentHelper.getEfficiencyModifier(player);
        return energized(player) && efficiency >= 0 && efficiency <= 5;
    }

    static void start(PlayerInteractEvent event) {
        if (!CopperWear.onServerThread() || event.action != PlayerInteractEvent.Action.LEFT_CLICK_BLOCK) return;
        EntityPlayer player = event.entityPlayer;
        ACTIVE.remove(player);
        ItemStack held = player.getHeldItem();
        if (held == null || !(held.getItem() instanceof CopperPickaxeItem)) return;
        if (event.world != player.worldObj || !allowBreak(player, held, event.x, event.y, event.z)) {
            event.setCanceled(true);
        } else if (!player.capabilities.isCreativeMode && event.useItem != Event.Result.DENY) {
            ACTIVE.put(player, new CopperMining(player, event.x, event.y, event.z));
        }
    }

    private HarvestHostAdapter.Session session(EntityPlayer player) {
        return HarvestHostAdapter.open(
            player.worldObj,
            player,
            x,
            y,
            z,
            facts -> new HarvestRules.Target(
                facts.getBlockId(),
                facts.getMetadata(),
                "material:rock",
                facts.getHardness(),
                facts.getBlockHarvestLevel(),
                true,
                false,
                false,
                false),
            (stack, target) -> CopperWear.usable(stack) ? CopperWearPolicy.PICKAXE : null);
    }

    static void speed(BreakSpeed event) {
        EntityPlayer player = event.entityPlayer;
        ItemStack stack = player.getHeldItem();
        if (stack == null || !(stack.getItem() instanceof CopperPickaxeItem)) return;
        HarvestRules.Target target = target(stack, event.block, event.metadata);
        if (target == null || !energized(player) || !(event.newSpeed > 0) || !Float.isFinite(event.newSpeed)) {
            event.newSpeed = 0;
            return;
        }
        event.newSpeed = HarvestHostAdapter.forgeBreakSpeed(
            target.getHardness(),
            event.newSpeed,
            PlayerStateModule.get(player)
                .getRawXp());
    }

    // C03-05. Only an admitted, still-live dig qualifies for the manager's progress or one-hit charge.
    static boolean canCharge(EntityPlayerMP player, int x, int y, int z) {
        CopperMining active = ACTIVE.get(player);
        return active != null && active.pendingDamage == 0
            && allowBreak(player, active.held, x, y, z)
            && active.matchesLive(player, x, y, z);
    }

    static boolean canFinish(EntityPlayer player, ItemStack stack, int x, int y, int z) {
        if (!allowBreak(player, stack, x, y, z)) return false;
        if (player.worldObj.isRemote || player.capabilities.isCreativeMode) return true;
        CopperMining active = ACTIVE.get(player);
        return active == null || (active.pendingDamage == 0 && active.matchesLive(player, x, y, z));
    }

    // ItemInWorldManager reaches this callback only after all Forge BreakEvent listeners have accepted the action.
    static boolean prepare(EntityPlayer player, ItemStack stack, int x, int y, int z) {
        if (!canFinish(player, stack, x, y, z)) return false;
        if (player.worldObj.isRemote || player.capabilities.isCreativeMode) return true;
        CopperMining active = ACTIVE.remove(player);
        // A direct server tryHarvestBlock also has a valid completion, but no chargeable progress updates.
        if (active == null) active = new CopperMining(player, x, y, z);
        HarvestRules.CompletionPlan plan = active.session(player)
            .complete(true);
        if (plan.getStatus() != HarvestRules.CompletionStatus.READY) return false;
        active.completionTick = player.worldObj.getTotalWorldTime();
        active.pendingDamage = plan.getRequestedItemDamage();
        ACTIVE.put(player, active);
        return true;
    }

    // Forge calls Item.onBlockDestroyed before removal and then clears a zero stack a second time.
    // These ores fire HarvestDrops after removal, even when doTileDrops suppresses item entities.
    static void harvested(HarvestDropsEvent event) {
        EntityPlayer player = event.harvester;
        if (!CopperWear.onServerThread() || player == null || event.world != player.worldObj) return;
        CopperMining active = ACTIVE.get(player);
        if (active == null || active.pendingDamage <= 0
            || active.completionTick != event.world.getTotalWorldTime()
            || !active.matches(player, event.x, event.y, event.z, event.block, event.blockMetadata)
            || target(active.held, event.block, event.blockMetadata) == null
            || !event.world.isAirBlock(event.x, event.y, event.z)) return;
        ACTIVE.remove(player);
        CopperWear.apply(active.held, active.pendingDamage, player);
    }
}
