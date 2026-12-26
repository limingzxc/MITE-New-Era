package com.github.limingzxc.mitenewera.item.repair;

import java.util.UUID;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.inventory.ContainerRepair;
import net.minecraft.inventory.ContainerWorkbench;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.item.damage.CopperPickaxeItem;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.trial.CopperOre;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.registry.GameRegistry;

/** D05-01. Exercise the registered copper chain in isolated vanilla containers without changing the world. */
public final class CopperBypassHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "D05-01-copper-bypass";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        EntityPlayerMP player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNEBypass"),
            new ItemInWorldManager(world));
        player.addExperience(200);
        player.inventory.setInventorySlotContents(0, new ItemStack(Items.apple, 3));
        Item item = GameRegistry.findItem(MiteNewEra.MODID, CopperPickaxeItem.REGISTRY_NAME);
        require(item instanceof CopperPickaxeItem, "Missing registered copper pickaxe");
        ItemStack first = new ItemStack(item);
        ItemStack second = new ItemStack(item);
        first.setItemDamage(3000);
        second.setItemDamage(3600);
        require(first.isItemDamaged() && second.isItemDamaged(), "Both copper inputs must have real wear");

        ContainerPlayer pack = new ContainerPlayer(player.inventory, false, player);
        ContainerWorkbench bench = new ContainerWorkbench(player.inventory, world, 0, 80, 0);
        for (Container grid : new Container[] { pack, bench }) {
            int slots = grid == pack ? 4 : 9;
            for (int index = 0; index < slots; index++) {
                ItemStack[] inputs = new ItemStack[slots];
                inputs[index] = new ItemStack(Blocks.log, 6, 0);
                reject(player, grid, "Instant oak planks, slot " + index, inputs);
                inputs[index].setStackDisplayName("Named oak");
                reject(player, grid, "Named oak, slot " + index, inputs);
            }
            grid.getSlot(slots)
                .putStack(null);
            grid.getSlot(1)
                .putStack(new ItemStack(Items.iron_pickaxe, 1, 180));
            grid.getSlot(2)
                .putStack(new ItemStack(Items.iron_pickaxe, 1, 175));
            require(
                grid.getSlot(0)
                    .getHasStack(),
                "Vanilla repair control failed");
            reject(player, grid, "Copper grid repair", first, second);
        }

        ItemStack ingot = new ItemStack(R196ContentItems.copperIngot());
        ItemStack leather = new ItemStack(Items.leather);
        ItemStack stick = new ItemStack(Items.stick);
        ItemStack plank = new ItemStack(Blocks.planks);
        reject(player, pack, "2x2 copper bench", ingot, leather, stick, plank);
        reject(player, bench, "3x3 copper bench", ingot, leather, null, stick, plank);
        reject(player, bench, "Mirrored copper bench", null, null, null, null, leather, ingot, null, plank, stick);
        reject(player, bench, "Copper pickaxe", ingot, ingot, ingot, null, stick, null, null, stick);

        ContainerRepair anvil = new ContainerRepair(player.inventory, world, 0, 80, 0, player);
        anvil.getSlot(0)
            .putStack(new ItemStack(Items.iron_pickaxe));
        anvil.updateItemName("control");
        require(
            anvil.getSlot(2)
                .getHasStack() && anvil.maximumCost > 0,
            "Vanilla rename control failed");
        first.getTagCompound()
            .setString("fixture", "keep");
        reject(player, anvil, "Copper rename", first);
        reject(player, anvil, "Copper anvil merge", first, second);
        reject(player, anvil, "Copper material repair", first, new ItemStack(R196ContentItems.copperNugget(), 4));
        ItemStack book = Items.enchanted_book.getEnchantedItemStack(new EnchantmentData(Enchantment.unbreaking, 1));
        reject(player, anvil, "Copper book", first, book);
        reject(player, anvil, "Copper right input", new ItemStack(Items.iron_pickaxe), second);

        FurnaceRecipes furnace = FurnaceRecipes.smelting();
        require(
            ItemStack.areItemStacksEqual(
                furnace.getSmeltingResult(new ItemStack(Blocks.iron_ore)),
                new ItemStack(Items.iron_ingot)),
            "Vanilla iron smelting control failed");
        for (int meta : new int[] { 0, 1 }) {
            ItemStack ore = new ItemStack(CopperOre.BLOCK, 1, meta);
            require(ore.getItem() != null && furnace.getSmeltingResult(ore) == null, "Vanilla copper smelting " + meta);
        }
        verifyBatchBypass(world);
    }

    /** D05-04. Exercise the native completion tick without installing a furnace in the test world. */
    private static void verifyBatchBypass(WorldServer world) {
        for (ItemStack input : new ItemStack[] { new ItemStack(Blocks.sand), new ItemStack(Blocks.sand, 3),
            new ItemStack(Blocks.sand, 4), new ItemStack(Blocks.sand, 4, 1), new ItemStack(Items.clay_ball),
            new ItemStack(Items.clay_ball, 4) }) {
            for (boolean named : new boolean[] { false, true }) {
                if (named) input.setStackDisplayName("Named input");
                require(
                    FurnaceRecipes.smelting()
                        .getSmeltingResult(input) == null,
                    "Vanilla furnace bypass for " + input);
                TileEntityFurnace furnace = new TileEntityFurnace();
                furnace.setWorldObj(world);
                furnace.setInventorySlotContents(0, input.copy());
                furnace.setInventorySlotContents(1, new ItemStack(Items.coal));
                furnace.furnaceBurnTime = 2;
                furnace.furnaceCookTime = 199;
                furnace.updateEntity();
                require(
                    furnace.furnaceBurnTime == 1 && furnace.furnaceCookTime == 0
                        && ItemStack.areItemStacksEqual(input, furnace.getStackInSlot(0))
                        && ItemStack.areItemStacksEqual(new ItemStack(Items.coal), furnace.getStackInSlot(1))
                        && furnace.getStackInSlot(2) == null,
                    "Vanilla furnace processed restricted input " + input);
            }
        }
        require(
            ItemStack.areItemStacksEqual(
                FurnaceRecipes.smelting()
                    .getSmeltingResult(new ItemStack(Blocks.clay)),
                new ItemStack(Blocks.hardened_clay)),
            "Vanilla clay block smelting control failed");
    }

    static void reject(EntityPlayerMP player, Container window, String scenario, ItemStack... inputs) {
        boolean anvil = window instanceof ContainerRepair;
        int result = anvil ? 2 : 0;
        int start = anvil ? 0 : 1;
        int size = anvil ? 2 : window instanceof ContainerPlayer ? 4 : 9;
        NBTBase inventory = player.inventory.writeToNBT(new NBTTagList())
            .copy();
        int rawXp = PlayerStateModule.get(player)
            .getRawXp();
        int total = player.experienceTotal;
        int level = player.experienceLevel;
        int score = player.getScore();
        for (int i = 0; i < size; i++) {
            window.getSlot(start + i)
                .putStack(i < inputs.length ? ItemStack.copyItemStack(inputs[i]) : null);
        }
        if (anvil) {
            ContainerRepair repair = (ContainerRepair) window;
            repair.updateItemName(inputs.length == 1 ? "forbidden" : "");
            require(repair.maximumCost == 0 && repair.stackSizeToBeUsedInRepair == 0, scenario + " retained a quote");
        }
        for (int mode : new int[] { 0, 1, 2, 4 }) {
            require(
                !window.getSlot(result)
                    .getHasStack(),
                scenario + " exposed a vanilla result");
            window.slotClick(result, mode == 4 ? 1 : 0, mode, player);
            for (int i = 0; i < size; i++) {
                ItemStack expected = i < inputs.length ? inputs[i] : null;
                require(
                    ItemStack.areItemStacksEqual(
                        expected,
                        window.getSlot(start + i)
                            .getStack()),
                    scenario + " changed input " + i + " in mode " + mode);
            }
            require(
                !window.getSlot(result)
                    .getHasStack() && player.inventory.getItemStack() == null
                    && inventory.equals(player.inventory.writeToNBT(new NBTTagList())),
                scenario + " changed output, inventory or cursor in mode " + mode);
            require(
                rawXp == PlayerStateModule.get(player)
                    .getRawXp() && total == player.experienceTotal
                    && level == player.experienceLevel
                    && score == player.getScore(),
                scenario + " changed XP in mode " + mode);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
