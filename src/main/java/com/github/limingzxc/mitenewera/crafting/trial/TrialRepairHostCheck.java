package com.github.limingzxc.mitenewera.crafting.trial;

import static com.github.limingzxc.mitenewera.crafting.trial.TrialCraftingHostCheck.ticks;
import static com.github.limingzxc.mitenewera.crafting.trial.TrialInventory.item;
import static com.github.limingzxc.mitenewera.item.HighDurabilityDamageNbt.REAL_DAMAGE_KEY;

import java.util.Arrays;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings.GameType;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** E04-03, P19. Exercise the real grid and duplicate FML tick events on an isolated survival player. */
public final class TrialRepairHostCheck implements HostRuleCheck {

    private static final int X = 12;
    private static final int Y = 249;
    private static final int Z = 12;
    // Provisional trial difficulty 1200 / 2, base 244, copper bonus .3, level zero.
    private static final int PERIOD = 187;

    @Override
    public String id() {
        return "E04-03-trial-repair";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        require(world.getBlock(X, Y, Z) == Blocks.air, "Repair fixture needs an empty cell");
        EntityPlayerMP player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNETrialRepair"),
            new ItemInWorldManager(world));
        new NetHandlerPlayServer(MinecraftServer.getServer(), new NetworkManager(false), player);
        player.theItemInWorldManager.setGameType(GameType.SURVIVAL);
        player.setPosition(X + 2.5, Y, Z + .5);
        PlayerState state = PlayerStateModule.getOrCreate(player);
        state.setFoodState(0, 6, 0, 0, 0, 0);
        try {
            for (String station : new String[] { "trial_station", "flint_bench", "copper_bench" }) {
                require(world.setBlock(X, Y, Z, Block.getBlockFromItem(item(station))), "Place " + station);
                TrialContainer table = TrialCrafting.container(player, world, X, Y, Z);
                player.openContainer = table;
                require(table != null && table.canInteractWith(player), "Cannot open " + station);
                Window window = new Window(player, table);
                if ("copper_bench".equals(station)) {
                    window.invalidInputs();
                    window.changedInputs();
                    window.fullPack();
                    window.complete(state);
                } else {
                    window.locked();
                }
                player.closeContainer();
            }
        } finally {
            world.setBlockToAir(X, Y, Z);
        }
    }

    private static final class Window {

        private final EntityPlayerMP player;
        private final TrialContainer table;
        private final ItemStack[] pack;

        Window(EntityPlayerMP player, TrialContainer table) {
            this.player = player;
            this.table = table;
            pack = player.inventory.mainInventory;
        }

        private ItemStack cell(int slot) {
            return table.getSlot(slot)
                .getStack();
        }

        private void click(int slot) {
            table.slotClick(slot, 0, 0, player);
        }

        private void put(int slot, ItemStack input) {
            require(cell(slot) == null && player.inventory.getItemStack() == null && pack[0] == null, "Setup");
            pack[0] = input.copy();
            click(table.getSlotFromInventory(player.inventory, 0).slotNumber);
            click(slot);
            require(player.inventory.getItemStack() == null && pack[0] == null, "Grid transfer left items");
            same(input, cell(slot), "Grid transfer changed input");
        }

        private void clearGrid() {
            for (int i = 1; i <= 9; i++) table.getSlot(i)
                .putStack(null);
        }

        private void pair() {
            put(2, pick(3800));
            put(9, pick(3000));
            same(pick(2000), cell(0), "Preview must have 2800 remaining without a 5% bonus");
        }

        private void locked() {
            pair();
            require(table.benchTooLow() && table.period() == 0, "Lower bench allowed a quote");
            click(0);
            table.slotClick(0, 0, 1, player);
            ticks(player, PERIOD);
            require(!table.running() && player.inventory.getItemStack() == null, "Lower bench allowed repair");
            same(pick(3800), cell(2), "Lower bench consumed first input");
            same(pick(3000), cell(9), "Lower bench consumed second input");
            same(pick(2000), cell(0), "Lost locked preview");
            emptyPack();
            clearGrid();
        }

        private void invalidInputs() {
            ItemStack enchanted = pick(3800);
            enchanted.addEnchantment(Enchantment.unbreaking, 1);
            reject(enchanted, pick(3000), null);
            reject(pick(3000), enchanted, null);
            ItemStack unknown = pick(3000);
            unknown.getTagCompound()
                .setInteger("fixture", 1);
            reject(pick(3800), unknown, null);
            ItemStack aux = new ItemStack(item("copper_pickaxe"), 1, 7);
            aux.setItemDamage(3000);
            require(
                aux.writeToNBT(new NBTTagCompound())
                    .getShort("Damage") == 7,
                "Fixture did not retain raw auxiliary data");
            reject(aux, pick(3800), null);
            ItemStack wrongType = pick(3800);
            wrongType.getTagCompound()
                .setShort(REAL_DAMAGE_KEY, (short) 3800);
            reject(wrongType, pick(3000), null);
            for (int damage : new int[] { -1, 0, 4800, 4801 }) {
                ItemStack malformed = pick(3800);
                malformed.getTagCompound()
                    .setInteger(REAL_DAMAGE_KEY, damage);
                reject(pick(3000), malformed, null);
            }
            reject(pick(0), pick(3000), null);
            reject(pick(3000), new ItemStack(Items.iron_pickaxe, 1, 70), null);
            ItemStack stacked = pick(3800);
            stacked.stackSize = 2;
            reject(stacked, pick(3000), null);
            reject(pick(3800), pick(3000), new ItemStack(Items.stick));
            reject(pick(3800), pick(3000), pick(1000));
        }

        private void reject(ItemStack first, ItemStack second, ItemStack extra) {
            put(2, first);
            put(9, second);
            if (extra != null) put(5, extra);
            click(0);
            require(cell(0) == null && !table.running(), "Invalid repair accepted " + first + " / " + second);
            same(first, cell(2), "Invalid repair changed first input");
            same(second, cell(9), "Invalid repair changed second input");
            same(extra, cell(5), "Invalid repair changed extra input");
            emptyPack();
            clearGrid();
        }

        private void changedInputs() {
            pair();
            click(0);
            ticks(player, PERIOD - 1);
            require(table.elapsed() == PERIOD - 1, "Repair timing before mutation");
            // No matrix callback. Same sum and preview, different inputs under the trial's strict policy.
            cell(2).setItemDamage(3700);
            cell(9).setItemDamage(3100);
            ticks(player, 1);
            require(!table.running() && table.elapsed() == 0, "Changed inputs retained the old order");
            same(pick(3700), cell(2), "First edit lost");
            same(pick(3100), cell(9), "Second edit lost");
            same(pick(2000), cell(0), "Same total should still preview");
            click(0);
            ticks(player, 2);
            require(table.elapsed() == 2, "Restart retained work");
            cell(9).setItemDamage(3200);
            ticks(player, 1);
            require(!table.running(), "Changed output retained the old order");
            same(pick(2100), cell(0), "Stale preview after wear changed");
            emptyPack();
            clearGrid();
        }

        private void fullPack() {
            pair();
            for (int i = 0; i < pack.length; i++) pack[i] = new ItemStack(Blocks.stone, 64);
            click(0);
            require(!table.running(), "Full pack started repair");
            pack[0] = null;
            click(0);
            ticks(player, PERIOD - 1);
            require(table.running(), "Empty slot failed to admit order");
            pack[0] = new ItemStack(Blocks.stone, 64);
            ticks(player, 1);
            require(!table.running(), "Full pack kept a finishable order");
            same(pick(3800), cell(2), "Full pack consumed first input");
            same(pick(3000), cell(9), "Full pack consumed second input");
            for (ItemStack stack : pack) same(new ItemStack(Blocks.stone, 64), stack, "Overwrote full pack");
            Arrays.fill(pack, null);
        }

        private void complete(PlayerState state) {
            for (int mode = 0; mode <= 6; mode++) {
                table.slotClick(0, mode == 0 ? 1 : 0, mode, player);
                require(!table.running() && player.inventory.getItemStack() == null, "Preview bypass " + mode);
                same(pick(2000), cell(0), "Preview changed");
                emptyPack();
            }
            player.inventory.setItemStack(pick(10));
            click(0);
            require(table.running() && table.period() == PERIOD, "Wrong level zero repair quote");
            ticks(player, 5);
            click(0);
            require(!table.running() && table.elapsed() == 0, "Repeated left click did not cancel");
            same(pick(10), player.inventory.getItemStack(), "Cancellation changed cursor");
            click(0);
            state.setFoodState(0, 0, 0, 0, 0, 0);
            ticks(player, 3);
            require(table.paused() && table.elapsed() == 0, "No energy must pause repair");
            state.setFoodState(0, 6, 0, 0, 0, 0);
            ticks(player, PERIOD - 1);
            same(pick(3800), cell(2), "Early first consumption");
            same(pick(3000), cell(9), "Early second consumption");
            emptyPack();
            cell(0).setItemDamage(1);
            cell(0).setStackDisplayName("forged preview");
            ticks(player, 1);
            require(!table.running(), "Order did not complete");
            click(0);
            ticks(player, PERIOD);
            same(pick(10), player.inventory.getItemStack(), "Cursor changed");
            player.inventory.setItemStack(null);
            result(2000);
            require(state.getRawXp() == 0, "Repair changed raw XP");

            state.changeExperience(40, false, player.getHealth());
            ProgressionBridge.projectVanillaFields(player, state);
            put(7, pick(1));
            put(3, pick(4798));
            same(pick(0), cell(0), "Remaining durability must cap at 4800");
            click(0);
            require(table.period() == 184, "Level one repair bonus");
            ticks(player, 184);
            result(0);
            require(
                state.getRawXp() == 40 && player.experienceTotal == 40 && player.experienceLevel == 1,
                "Repair charged XP or a vanilla level");
        }

        private void emptyPack() {
            for (ItemStack stack : pack) require(stack == null, "Unexpected item in backpack");
        }

        private void result(int damage) {
            for (int i = 0; i <= 9; i++) require(cell(i) == null, "Leftover repair slot " + i);
            int outputs = 0;
            for (ItemStack stack : pack) {
                if (stack == null) continue;
                outputs++;
                same(pick(damage), stack, "Incorrect repair output");
                NBTTagCompound saved = stack.writeToNBT(new NBTTagCompound());
                require(saved.getShort("Damage") == 0 && stack.getMaxDamage() == 4800, "Incorrect tool identity");
                if (damage > 0) {
                    NBTTagCompound tag = saved.getCompoundTag("tag");
                    require(tag.hasKey(REAL_DAMAGE_KEY, 3) && tag.getInteger(REAL_DAMAGE_KEY) == damage, "Damage tag");
                }
                same(pick(damage), ItemStack.loadItemStackFromNBT((NBTTagCompound) saved.copy()), "Repair NBT reload");
            }
            require(outputs == 1, "Expected one repair output");
            Arrays.fill(pack, null);
        }
    }

    private static ItemStack pick(int damage) {
        ItemStack stack = new ItemStack(item("copper_pickaxe"));
        stack.setItemDamage(damage);
        return stack;
    }

    private static void same(ItemStack expected, ItemStack actual, String message) {
        require(ItemStack.areItemStacksEqual(expected, actual), message);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
