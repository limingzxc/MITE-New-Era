package com.github.limingzxc.mitenewera.crafting;

import java.util.Arrays;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.Observation;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.Status;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Grid;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Match;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** One server-owned session per live container. The vanilla result slot is empty throughout. */
public final class TimedCrafting {

    public interface Owner {

        TimedCrafting mitenewera$crafting();
    }

    private static final int PROPERTY = 210;
    private static final int RECIPE = 0, GRADE = 1, PERIOD = 2, PROGRESS = 3, MESSAGE = 4, PRICE = 5;
    public static final int RUNNING = 100, PAUSED = 101, FULL = 102, READY = 103, COMPLETE = 104;
    private final int[] view = { -1, 2, 0, 0, 0, 0 };
    private final int[] sent = { -1, 2, 0, 0, 0, 0 };
    private CraftingSessionRules.State session;
    private ItemStack[] inputs;
    private int selected = 2;
    private long version;
    private long lastTick = Long.MIN_VALUE;
    private boolean repeat;
    private boolean committing;

    public static TimedCrafting of(Container menu) {
        if (!(menu instanceof ContainerPlayer || menu instanceof ToolBench.Menu)) return null;
        return ((Owner) menu).mitenewera$crafting();
    }

    public static final class Ticks {

        @SubscribeEvent
        public void onPlayerTick(TickEvent.PlayerTickEvent event) {
            if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) return;
            EntityPlayerMP player = (EntityPlayerMP) event.player;
            TimedCrafting owner = of(player.openContainer);
            if (owner != null) owner.tick(player);
        }
    }

    public void acceptProperty(int key, int value) {
        if (key >= PROPERTY && key < PROPERTY + view.length) view[key - PROPERTY] = value;
    }

    private void sync(EntityPlayerMP player) {
        if (player.playerNetServerHandler == null) return;
        for (int i = 0; i < view.length; i++) {
            if (view[i] != sent[i]) {
                player.sendProgressBarUpdate(player.openContainer, PROPERTY + i, view[i]);
                sent[i] = view[i];
            }
        }
    }

    public int grade() {
        return view[GRADE];
    }

    public int period() {
        return view[PERIOD];
    }

    public int elapsed() {
        return view[PROGRESS];
    }

    public int message() {
        return view[MESSAGE];
    }

    public int price() {
        return view[PRICE];
    }

    public CraftingRecipe recipe() {
        return EarlyRecipes.INSTANCE.at(view[RECIPE]);
    }

    public void close() {
        session = null;
        inputs = null;
        repeat = false;
        selected = 2;
        view[RECIPE] = -1;
        view[PROGRESS] = 0;
        Arrays.fill(sent, Integer.MIN_VALUE);
    }

    /** Even an identical stack put back before the next END event invalidates the running job. */
    public void mutated() {
        if (committing) return;
        inputs = null;
        reset();
    }

    private static InventoryCrafting matrix(Container menu) {
        return menu instanceof ContainerPlayer ? ((ContainerPlayer) menu).craftMatrix
            : ((ToolBench.Menu) menu).craftMatrix;
    }

    public boolean click(Container menu, EntityPlayer player, int button, int mode) {
        if (menu != player.openContainer || player.inventory.getItemStack() != null) return false;
        Grid grid = EarlyCraftingItems.grid(matrix(menu));
        Match match = grid == null ? null
            : EarlyRecipes.INSTANCE.rules()
                .firstMatch(grid);
        if (match == null) return false;
        // Allow the host's drag bookkeeping, but there is no result to collect by drag or number key.
        if (mode == 5) return false;
        if (committing || !(player instanceof EntityPlayerMP)
            || !player.isEntityAlive()
            || !menu.canInteractWith(player)
            || (mode != 0 && mode != 1)
            || (button != 0 && button != 1)) return true;
        EntityPlayerMP server = (EntityPlayerMP) player;
        Observation current = observe(server, match);
        if (button == 1) {
            if (session != null) {
                reset();
            } else if (match.getRecipe()
                .getMaximumQuality() != null) {
                    int level = ProgressionRules.levelForRawXp(
                        PlayerStateModule.get(player)
                            .getRawXp(),
                        player.capabilities.isCreativeMode);
                    selected = selected < match.getRecipe()
                        .getMaximumQuality() ? selected + 1 : Math.max(0, Math.min(2, 2 + level / 10));
                    current = observe(server, match);
                }
        } else if (session == null && current.getQuote()
            .canStart()) {
                repeat = mode == 1 && current.getQuote()
                    .getTerms()
                    .getXpCost() == 0;
                start(current);
            }
        show(current, false);
        sync(server);
        return true;
    }

    private void start(Observation current) {
        session = CraftingSessionRules.start(CraftingSessionRules.select(current), false);
    }

    private void reset() {
        session = null;
        repeat = false;
    }

    private boolean changed(InventoryCrafting matrix) {
        if (inputs == null || inputs.length != matrix.getSizeInventory()) return true;
        for (int i = 0; i < inputs.length; i++)
            if (!ItemStack.areItemStacksEqual(inputs[i], matrix.getStackInSlot(i))) return true;
        return false;
    }

    private void snapshot(InventoryCrafting matrix) {
        inputs = new ItemStack[matrix.getSizeInventory()];
        for (int i = 0; i < inputs.length; i++) inputs[i] = ItemStack.copyItemStack(matrix.getStackInSlot(i));
        version++;
    }

    private Observation observe(EntityPlayerMP player, Match match) {
        Container menu = player.openContainer;
        InventoryCrafting matrix = matrix(menu);
        CraftingRecipe recipe = match.getRecipe();
        if (changed(matrix)) {
            reset();
            snapshot(matrix);
            selected = 2;
        }
        int bench = menu instanceof ToolBench.Menu ? ((ToolBench.Menu) menu).material : -1;
        PlayerState data = PlayerStateModule.get(player);
        int level = ProgressionRules.levelForRawXp(data.getRawXp(), player.capabilities.isCreativeMode);
        World world = player.worldObj;
        boolean web = world.getBlock(
            MathHelper.floor_double(player.posX),
            MathHelper.floor_double(player.boundingBox.minY + 1),
            MathHelper.floor_double(player.posZ)) == Blocks.web;
        CraftingQuoteRules.Context context = EarlyRecipes
            .context(recipe, bench, data.getRawXp(), level, data.hasFoodEnergy(), web);
        return CraftingSessionRules.observe(
            EarlyRecipes.INSTANCE.rules(),
            match.getGrid(),
            context,
            recipe.getMaximumQuality() == null ? null : selected,
            recipe.getId(),
            version);
    }

    public void tick(EntityPlayerMP player) {
        Container menu = player.openContainer;
        if (committing || of(menu) != this || player.worldObj.isRemote) return;
        if (!player.isEntityAlive() || !menu.canInteractWith(player)) {
            close();
            return;
        }
        long now = player.worldObj.getTotalWorldTime();
        if (now == lastTick) return;
        lastTick = now;
        InventoryCrafting matrix = matrix(menu);
        if (inputs != null && !changed(matrix) && view[RECIPE] == -1) return;
        Grid grid = EarlyCraftingItems.grid(matrix);
        Match match = grid == null ? null
            : EarlyRecipes.INSTANCE.rules()
                .firstMatch(grid);
        if (match == null) {
            reset();
            snapshot(matrix);
            view[RECIPE] = -1;
            view[PROGRESS] = 0;
            sync(player);
            return;
        }
        Observation current = observe(player, match);
        boolean full = false;
        if (session != null) {
            session = CraftingSessionRules.tick(session, current, true, true, true);
            if (session.getStatus() == Status.RESET) reset();
            else if (session.getStatus() == Status.FINISHABLE && current.getQuote()
                .canAdvance()) {
                    CraftingSessionRules.CompletionIntent intent = CraftingSessionRules
                        .planCompletion(session, current, session.getRevision(), version, version, true, true);
                    if (intent.isReady() && !changed(matrix)) {
                        ItemStack product = EarlyCraftingItems.output(match.getRecipe(), selected);
                        ItemStack[] next = insert(player.inventory.mainInventory, product);
                        if (next != null && match.getRecipe()
                            .getMatchOrder() == 788) next = insert(next, new ItemStack(Items.bowl));
                        if (next == null) full = true;
                        else {
                            committing = true;
                            try {
                                session = CraftingSessionRules.acknowledgeCompletion(session, intent, true);
                                for (int index : match.getMatchedInputSlots()) matrix.decrStackSize(index, 1);
                                for (int i = 0; i < next.length; i++) {
                                    if (next[i] != player.inventory.mainInventory[i])
                                        player.inventory.setInventorySlotContents(i, next[i]);
                                }
                                player.inventory.markDirty();
                                int xp = intent.getQuote()
                                    .getTerms()
                                    .getXpCost();
                                if (xp > 0) ProgressionBridge.changeExperience(player, -xp);
                                product.onCrafting(player.worldObj, player, product.stackSize);
                                snapshot(matrix);
                                boolean again = repeat;
                                reset();
                                Grid after = EarlyCraftingItems.grid(matrix);
                                Match nextMatch = after == null ? null
                                    : EarlyRecipes.INSTANCE.rules()
                                        .firstMatch(after);
                                if (nextMatch == null) {
                                    view[RECIPE] = -1;
                                    view[MESSAGE] = COMPLETE;
                                    view[PROGRESS] = 0;
                                    sync(player);
                                    return;
                                }
                                if (nextMatch.getRecipe() != match.getRecipe()) {
                                    selected = 2;
                                    again = false;
                                }
                                current = observe(player, nextMatch);
                                if (again && current.getQuote()
                                    .canStart()) {
                                    repeat = true;
                                    start(current);
                                }
                            } finally {
                                committing = false;
                            }
                        }
                    }
                }
        }
        show(current, full);
        sync(player);
    }

    private void show(Observation observation, boolean full) {
        CraftingQuoteRules.Quote quote = observation.getQuote();
        view[RECIPE] = quote.getMatch()
            .getRecipe()
            .getMatchOrder();
        view[GRADE] = selected;
        view[PERIOD] = quote.canStart() ? quote.getTerms()
            .getPeriodTicks() : 0;
        view[PRICE] = quote.canStart() ? quote.getTerms()
            .getXpCost() : 0;
        view[PROGRESS] = session == null ? 0 : session.getElapsedTicks();
        view[MESSAGE] = !quote.canStart() ? quote.getReason()
            .ordinal() : full ? FULL : session == null ? READY : !quote.canAdvance() ? PAUSED : RUNNING;
    }

    /** Plan the entire award before changing any input. Untouched inventory references stay identical. */
    static ItemStack[] insert(ItemStack[] inventory, ItemStack product) {
        ItemStack[] next = inventory.clone();
        int left = product.stackSize;
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < next.length && left > 0; i++) {
            ItemStack old = next[i];
            if (pass == 0 && (old == null || !old.isStackable()
                || !old.isItemEqual(product)
                || !ItemStack.areItemStackTagsEqual(old, product))) continue;
            if (pass == 1 && old != null) continue;
            int before = old == null ? 0 : old.stackSize;
            int amount = Math.min(left, Math.min(64, product.getMaxStackSize()) - before);
            if (amount <= 0) continue;
            next[i] = (old == null ? product : old).copy();
            next[i].stackSize = before + amount;
            left -= amount;
        }
        return left == 0 ? next : null;
    }
}
