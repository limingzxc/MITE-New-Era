package com.github.limingzxc.mitenewera.harvest;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.S23PacketBlockChange;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;

import com.github.limingzxc.mitenewera.crafting.ToolBench;
import com.github.limingzxc.mitenewera.furnace.FurnaceBlock;
import com.github.limingzxc.mitenewera.harvest.HarvestRules.Preview;
import com.github.limingzxc.mitenewera.harvest.HarvestRules.Target;
import com.github.limingzxc.mitenewera.harvest.HarvestRules.Tool;
import com.github.limingzxc.mitenewera.item.EarlyTool;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.action.ActionCosts;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules;

/** Live R196 block profiles are separate from the host's vanilla tool levels. */
public final class EarlyHarvest {

    private EarlyHarvest() {}

    public static boolean handles(Block b, EntityPlayer player, World world, int x, int y, int z) {
        return player != null && !player.capabilities.isCreativeMode
            && !(player instanceof FakePlayer)
            && (b == Blocks.log || b == Blocks.log2
                || b == Blocks.planks
                || b == Blocks.leaves
                || b == Blocks.leaves2
                || b == Blocks.tallgrass
                || (b == Blocks.double_plant && LayeredHardness.isGrassAt(world, x, y, z))
                || b == Blocks.web
                || b == Blocks.gravel
                || b == Blocks.dirt
                || b == Blocks.grass
                || b == Blocks.sand
                || b == Blocks.clay
                || b == Blocks.stone
                || b == Blocks.cobblestone
                || b == Blocks.coal_ore
                || b == Blocks.redstone_ore
                || b == Blocks.lit_redstone_ore
                || b == Blocks.wool
                || b == Blocks.chest
                || b == Blocks.fence
                || b == Blocks.ladder
                || b == Blocks.wooden_door
                || b == Blocks.sandstone
                || b == Blocks.iron_ore
                || b == Blocks.gold_ore
                || b == Blocks.lapis_ore
                || b == Blocks.emerald_ore
                || b == Blocks.diamond_ore
                || b == Blocks.quartz_ore
                || b == Blocks.furnace
                || b == Blocks.lit_furnace
                || b instanceof CopperOre
                || b instanceof ToolBench
                || b instanceof FurnaceBlock);
    }

    public static float hardness(Block b, float actual) {
        if (actual <= 0) return actual;
        if (b == Blocks.web) return .1f;
        if (b == Blocks.ladder) return .5f;
        if (b == Blocks.fence) return .4f;
        if (b == Blocks.wooden_door) return .25f;
        if (b == Blocks.chest) return .2f;
        if (b == Blocks.quartz_ore || b == Blocks.redstone_ore || b == Blocks.lit_redstone_ore) return 3f;
        if (b == Blocks.log || b == Blocks.log2 || b == Blocks.coal_ore) return 1.2f;
        if (b == Blocks.planks || b == Blocks.clay) return .8f;
        if (b == Blocks.grass || b == Blocks.dirt) return .5f;
        if (b == Blocks.sand) return .4f;
        if (b == Blocks.stone || b == Blocks.gold_ore) return 2.4f;
        if (b == Blocks.furnace || b == Blocks.lit_furnace) return 2f;
        return actual;
    }

    private static int amplifier(EntityPlayer player, Potion potion) {
        PotionEffect effect = player.getActivePotionEffect(potion);
        return effect == null ? -1 : Math.max(-1, Math.min(255, effect.getAmplifier()));
    }

    public static Preview preview(Block block, World world, int x, int y, int z, EntityPlayer player) {
        Material material = block.getMaterial();
        boolean rock = material == Material.rock;
        boolean wood = material == Material.wood;
        boolean plant = material == Material.leaves || material == Material.vine
            || material == Material.plants
            || material == Material.cloth
            || block == Blocks.web;
        int level = block == Blocks.log || block == Blocks.log2 || block == Blocks.sandstone ? 1
            : block == Blocks.diamond_ore ? 4 : block == Blocks.emerald_ore ? 3 : rock ? 2 : 0;
        int meta = world.getBlockMetadata(x, y, z);
        float h = hardness(block, block.getBlockHardness(world, x, y, z));
        Target target = new Target(
            "block:" + Block.blockRegistry.getNameForObject(block),
            meta,
            rock ? "rock" : wood ? "wood" : plant ? "plant" : material == Material.clay ? "clay" : "soil",
            h,
            level,
            level > 0,
            block instanceof ToolBench,
            block == Blocks.web,
            false);
        ItemStack stack = player.getHeldItem();
        Tool tool = null;
        if (stack != null && stack.getItem() instanceof EarlyTool
            && stack.stackSize == 1
            && stack.getItemDamage() < stack.getMaxDamage())
            tool = ((EarlyTool) stack.getItem()).kind()
                .mining(block);
        PlayerState state = PlayerStateModule.get(player);
        int xp = state == null ? 0 : state.getRawXp();
        return HarvestRules.previewSurvival(
            target,
            tool,
            new HarvestRules.Modifiers(
                Math.max(0, Math.min(5, EnchantmentHelper.getEfficiencyModifier(player))),
                amplifier(player, Potion.digSpeed),
                amplifier(player, Potion.digSlowdown),
                player.isInsideOfMaterial(Material.water),
                EnchantmentHelper.getAquaAffinityModifier(player),
                player.onGround,
                state != null && state.hasFoodEnergy(),
                ProgressionRules.levelForRawXp(xp, false)));
    }

    /** The vanilla client sends START and FINISH. Progress belongs to this one server-side interval. */
    public static final class Dig {

        public final int x, y, z;
        private final World world;
        private final Block block;
        private final int meta, slot;
        private final ItemStack initial;
        private long lastTick;
        private float progress;
        private int stage;
        private boolean finish;

        public Dig(EntityPlayerMP player, int x, int y, int z, Preview start) {
            this.x = x;
            this.y = y;
            this.z = z;
            world = player.worldObj;
            block = world.getBlock(x, y, z);
            meta = world.getBlockMetadata(x, y, z);
            slot = player.inventory.currentItem;
            initial = ItemStack.copyItemStack(player.getHeldItem());
            lastTick = world.getTotalWorldTime();
            progress = start.getCalculatedProgress();
        }

        public boolean matches(int px, int py, int pz) {
            return px == x && py == y && pz == z;
        }

        public boolean valid(EntityPlayerMP player) {
            // Use the same origin and reach as NetHandlerPlayServer.processPlayerDigging.
            // Measuring from the feet instead rejects diagonal overhead targets after START.
            double reach = player.theItemInWorldManager.getBlockReachDistance() + 1;
            if (world != player.worldObj || !player.isEntityAlive()
                || player.getDistanceSq(x + .5, y - 1.0, z + .5) > reach * reach
                || !world.blockExists(x, y, z)
                || world.getBlock(x, y, z) != block
                || world.getBlockMetadata(x, y, z) != meta
                || player.inventory.currentItem != slot
                || !ItemStack.areItemStacksEqual(initial, player.getHeldItem())) return false;
            return handles(block, player, world, x, y, z) && preview(block, world, x, y, z, player).isAllowed();
        }

        public void requestFinish() {
            finish = true;
        }

        public boolean ready() {
            return finish && progress >= 1f;
        }

        public void pulse(EntityPlayerMP player) {
            if (progress >= 1f || lastTick == world.getTotalWorldTime()) return;
            lastTick = world.getTotalWorldTime();
            HarvestRules.UpdatePlan plan = HarvestRules
                .planSurvivalUpdate(preview(block, world, x, y, z, player), true, true, true, true, false, 0);
            ActionCosts.charge(player, plan.getHunger());
            progress += plan.getProgress();
            int next = Math.min(9, (int) (progress * 10));
            if (next != stage) {
                stage = next;
                world.destroyBlockInWorldPartially(player.getEntityId(), x, y, z, next);
            }
        }

        public void clear(EntityPlayerMP player, boolean resend) {
            world.destroyBlockInWorldPartially(player.getEntityId(), x, y, z, -1);
            if (resend && world == player.worldObj
                && world.blockExists(x, y, z)
                && player.playerNetServerHandler != null)
                player.playerNetServerHandler.sendPacket(new S23PacketBlockChange(x, y, z, world));
        }
    }
}
