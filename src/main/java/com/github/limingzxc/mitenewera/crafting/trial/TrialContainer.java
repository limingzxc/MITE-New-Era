package com.github.limingzxc.mitenewera.crafting.trial;

import static com.github.limingzxc.mitenewera.crafting.trial.TrialInventory.label;
import static com.github.limingzxc.mitenewera.crafting.trial.TrialInventory.message;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCraftResult;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Reason;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.CompletionIntent;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.Observation;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.State;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.Status;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Grid;
import com.github.limingzxc.mitenewera.crafting.trial.TrialRecipe.Bench;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** One private 3x3 grid and one server-owned order per open window. Slot zero is never inventory. */
public final class TrialContainer extends Container {

    private final InventoryCrafting matrix = new InventoryCrafting(this, 3, 3);
    private final InventoryCraftResult preview = new InventoryCraftResult();
    private final EntityPlayer owner;
    private final World world;
    private final int x;
    private final int y;
    private final int z;
    private final Block station;
    private final Bench bench;
    private int lastTick;
    private long inputVersion;
    private TrialRecipe selected;
    private TrialRepair repair;
    private State state;
    private boolean committing;
    private boolean closed;
    private int elapsed;
    private int period;
    private int phase;
    private final int[] sent = { -1, -1, -1, -1, -1 };

    TrialContainer(EntityPlayer player, World world, int x, int y, int z, Block station, Bench bench) {
        this.owner = player;
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        this.station = station;
        this.bench = bench;
        addSlotToContainer(new Slot(preview, 0, 124, 35) {

            @Override
            public boolean canTakeStack(EntityPlayer player) {
                return false;
            }

            @Override
            public boolean isItemValid(ItemStack stack) {
                return false;
            }

            @Override
            public ItemStack decrStackSize(int count) {
                return null;
            }
        });
        for (int i = 0; i < 9; i++) {
            addSlotToContainer(new Slot(matrix, i, 30 + 18 * (i % 3), 17 + 18 * (i / 3)));
        }
        for (int i = 0; i < 27; i++) {
            addSlotToContainer(new Slot(player.inventory, 9 + i, 8 + 18 * (i % 9), 84 + 18 * (i / 9)));
        }
        for (int i = 0; i < 9; i++) {
            addSlotToContainer(new Slot(player.inventory, i, 8 + 18 * i, 142));
        }
    }

    public String benchId() {
        return bench.id;
    }

    public int elapsed() {
        return elapsed;
    }

    public int period() {
        return period;
    }

    public boolean running() {
        return phase != 0;
    }

    public boolean paused() {
        return phase == 2;
    }

    /** Display hint only. The host authorizes each order using the full quote. */
    public boolean benchTooLow() {
        Float required = selected == null ? null : selected.recipe.getRequiredBenchDurability();
        return required != null && bench.durability < required;
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return player == owner && !closed
            && player.worldObj == world
            && player.isEntityAlive()
            && !player.isPlayerSleeping()
            && player.getDistanceSq(x + .5, y + .5, z + .5) <= 25
            && world.getBlock(x, y, z) == station;
    }

    @Override
    public boolean canDragIntoSlot(Slot slot) {
        return slot.inventory != preview && super.canDragIntoSlot(slot);
    }

    @Override
    public boolean func_94530_a(ItemStack stack, Slot slot) {
        return slot.inventory != preview && super.func_94530_a(stack, slot);
    }

    @Override
    public ItemStack slotClick(int index, int button, int mode, EntityPlayer player) {
        if (!canInteractWith(player) || player.openContainer != this
            || index >= inventorySlots.size()
            || (index < 0 && index != -999)) return null;
        if (index == 0) {
            // Slot zero is a command even with a carried stack. Never merge or move the cursor here.
            if (!world.isRemote && mode == 0 && button == 0) toggle();
            return null;
        }
        ItemStack result = super.slotClick(index, button, mode, player);
        // In-place stack merges may only mark a slot dirty and skip InventoryCrafting's callback.
        refresh();
        return result;
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if (index <= 0 || index >= inventorySlots.size() || !canInteractWith(player) || player.openContainer != this)
            return null;
        Slot source = getSlot(index);
        ItemStack stack = source.getStack();
        if (stack == null) return null;
        ItemStack before = stack.copy();
        // Shift returns grid items to the backpack or swaps backpack and hotbar. Never fill the grid implicitly.
        int first = index < 10 ? 10 : index < 37 ? 37 : 10;
        int end = index < 37 ? 46 : 37;
        if (!mergeItemStack(stack, first, end, false) || before.stackSize == stack.stackSize) return null;
        if (stack.stackSize == 0) source.putStack(null);
        else source.onSlotChanged();
        source.onPickupFromSlot(player, stack);
        refresh();
        return before;
    }

    @Override
    public void onCraftMatrixChanged(IInventory changed) {
        if (changed == matrix && !committing && !closed) {
            inputVersion++;
            refresh();
        }
    }

    /** Predict only the displayed item locally. The host quotes the actual grid again on each action. */
    private Observation refresh() {
        if (closed || committing) return null;
        Grid grid = TrialInventory.read(matrix);
        TrialRepair candidate = grid == null ? TrialInventory.repair(matrix, repair) : null;
        TrialRecipe next = candidate == null ? TrialRecipe.match(grid) : TrialRecipe.PICKAXE;
        if (next != selected || candidate != repair) {
            selected = next;
            repair = candidate;
            preview.setInventorySlotContents(0, next == null ? null : TrialInventory.output(next, repair));
            if (!world.isRemote) stop();
        } else if (repair != null) {
            ItemStack expected = TrialInventory.output(next, repair);
            if (!ItemStack.areItemStacksEqual(preview.getStackInSlot(0), expected)) {
                preview.setInventorySlotContents(0, expected);
            }
        }
        if (world.isRemote) return null;
        if (next == null) {
            period = 0;
            return null;
        }
        PlayerState facts = PlayerStateModule.getOrCreate(owner);
        boolean web = world.getBlock(
            MathHelper.floor_double(owner.posX),
            MathHelper.floor_double(owner.posY + owner.getEyeHeight()),
            MathHelper.floor_double(owner.posZ)) == Blocks.web;
        boolean energy = facts.getSatiation() + facts.getNutrition() != 0;
        Observation current = repair == null ? next.observe(bench, grid, facts.getRawXp(), energy, web, inputVersion)
            : repair.observe(bench, facts.getRawXp(), energy, web, inputVersion);
        period = current.getQuote()
            .canStart()
                ? current.getQuote()
                    .getTerms()
                    .getPeriodTicks()
                : 0;
        return current;
    }

    private void stop() {
        state = null;
        phase = elapsed = 0;
    }

    private void toggle() {
        if (state != null) {
            stop();
            message(owner, "cancel");
            return;
        }
        Observation start = refresh();
        if (start == null) return;
        if (!start.getQuote()
            .canStart()) {
            Reason reason = start.getQuote()
                .getReason();
            if (reason == Reason.STATION_REQUIRED || reason == Reason.STATION_MATERIAL_LOW) {
                message(owner, "bench", label(selected.benchId()));
            } else {
                message(owner, "web");
            }
            return;
        }
        if (TrialInventory.planOutput(owner, selected, repair) == null) {
            message(owner, "full");
            return;
        }
        state = CraftingSessionRules.start(CraftingSessionRules.select(start), false);
        lastTick = owner.ticksExisted;
        phase = start.getQuote()
            .canAdvance() ? 1 : 2;
        message(owner, "start", label(TrialInventory.output(selected)), period);
        if (paused()) message(owner, "paused");
    }

    void advance(EntityPlayer player) {
        if (world.isRemote || player != owner || player.openContainer != this || closed) return;
        if (!canInteractWith(player)) {
            stop();
            return;
        }
        if (lastTick == owner.ticksExisted) return;
        lastTick = owner.ticksExisted;
        Observation current = refresh();
        if (state == null || current == null) return;
        state = CraftingSessionRules.tick(state, current, true, true, true);
        if (state.getStatus() == Status.RESET) {
            stop();
            message(
                owner,
                current.getQuote()
                    .canStart() ? "cancel" : "web");
            return;
        }
        elapsed = state.getElapsedTicks();
        phase = state.getStatus() == Status.PAUSED ? 2 : 1;
        if (state.getStatus() == Status.FINISHABLE) finish(current);
    }

    /** The final tick's fresh quote and inventory plan are used synchronously before any external notification. */
    private void finish(Observation current) {
        CompletionIntent intent = CraftingSessionRules
            .planCompletion(state, current, state.getRevision(), inputVersion, 0, true, true);
        if (!intent.isReady() || intent.getQuote()
            .getTerms()
            .getXpCost() != 0) {
            stop();
            message(owner, "cancel");
            return;
        }
        TrialRecipe made = selected;
        boolean repairing = repair != null;
        ItemStack[] after = TrialInventory.planOutput(owner, made, repair);
        if (after == null) {
            stop();
            message(owner, "full");
            return;
        }
        committing = true;
        try {
            for (int cell : intent.getQuote()
                .getMatch()
                .getMatchedInputSlots()) matrix.decrStackSize(cell, 1);
            System.arraycopy(after, 0, owner.inventory.mainInventory, 0, after.length);
            owner.inventory.markDirty();
            state = CraftingSessionRules.acknowledgeCompletion(state, intent, true);
        } finally {
            committing = false;
        }
        stop();
        inputVersion++;
        refresh();
        detectAndSendChanges();
        message(owner, "done", label(TrialInventory.output(made)), made.recipe.getOutputCount());
        if (!repairing && TrialRecipe.TUTORIAL.contains(made)) message(owner, "next" + made.recipe.getMatchOrder());
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (world.isRemote || crafters.isEmpty()) return;
        // A late-game order with negative XP can exceed both signed and unsigned short ranges.
        send(0, elapsed & 0xffff);
        send(1, period & 0xffff);
        send(3, elapsed >>> 16);
        send(4, period >>> 16);
        send(2, phase);
    }

    private void send(int key, int value) {
        if (value == sent[key]) return;
        for (ICrafting listener : crafters) listener.sendProgressBarUpdate(this, key, value);
        sent[key] = value;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void updateProgressBar(int key, int value) {
        if (key == 0 || key == 3) elapsed = mergeProgress(elapsed, value, key == 3);
        else if (key == 1 || key == 4) period = mergeProgress(period, value, key == 4);
        else if (key == 2) phase = value;
    }

    static int mergeProgress(int current, int word, boolean high) {
        return high ? (current & 0xffff) | (word << 16) : (current & 0xffff0000) | (word & 0xffff);
    }

    @Override
    public void onContainerClosed(EntityPlayer player) {
        if (player != owner || closed) return;
        closed = true;
        stop();
        period = 0;
        preview.setInventorySlotContents(0, null);
        if (world.isRemote) return;
        super.onContainerClosed(player);
        for (int i = 0; i < 9; i++) {
            ItemStack left = matrix.getStackInSlotOnClosing(i);
            if (left != null) player.dropPlayerItemWithRandomChoice(left, false);
        }
    }
}
