package com.github.limingzxc.mitenewera.player.food;

import java.util.Objects;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChatComponentTranslation;

import com.github.limingzxc.mitenewera.content.ContentCatalog.FoodDefinition;
import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.network.PlayerStateNetwork;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.action.MovementEnergyRules;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Completion;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Context;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.FoodUseDefinition;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.HeldStack;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Reason;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Session;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.State;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.EffectKind;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.EffectRequest;

/** Transient, entity-local ownership. Only the server can advance or commit a meal. */
public final class FoodUseBridge {

    public interface Access {

        FoodUseBridge mitenewera$meal();

        void mitenewera$meal(FoodUseBridge meal);

        boolean mitenewera$using(ItemStack stack, int remaining);
    }

    private final ItemStack original;
    private final ItemStack snapshot;
    private final int slot;
    private final int dimension;
    private final PlayerState owner;
    private final HeldStack held;
    private final Session session;

    private FoodUseBridge(EntityPlayer player, ItemStack stack, PlayerState owner, HeldStack held, Session session) {
        original = stack;
        snapshot = stack.copy();
        slot = player.inventory.currentItem;
        dimension = player.dimension;
        this.owner = owner;
        this.held = held;
        this.session = session;
    }

    public static boolean handles(Item item, EntityPlayer player) {
        return profile(item) != null && MovementEnergyRules.enabled(player);
    }

    private static OrdinaryFood profile(Item item) {
        if (item == Items.apple) return OrdinaryFood.RED_APPLE;
        if (item == Items.bread) return OrdinaryFood.BREAD;
        if (item == EarlyContent.DOUGH) return OrdinaryFood.DOUGH;
        if (item == Items.wheat_seeds) return OrdinaryFood.SEEDS;
        if (item == Items.mushroom_stew) return OrdinaryFood.STEW;
        if (item == Items.beef) return OrdinaryFood.BEEF;
        if (item == Items.cooked_beef) return OrdinaryFood.STEAK;
        if (item == Items.porkchop) return OrdinaryFood.PORK;
        if (item == Items.cooked_porkchop) return OrdinaryFood.COOKED_PORK;
        if (item == Items.chicken) return OrdinaryFood.CHICKEN;
        if (item == Items.cooked_chicken) return OrdinaryFood.COOKED_CHICKEN;
        if (item == EarlyContent.LAMB) return OrdinaryFood.LAMB;
        if (item == EarlyContent.COOKED_LAMB) return OrdinaryFood.COOKED_LAMB;
        if (item == EarlyContent.ORANGE) return OrdinaryFood.ORANGE;
        if (item == EarlyContent.BANANA) return OrdinaryFood.BANANA;
        return null;
    }

    public static FoodDefinition definition(Item item) {
        OrdinaryFood food = profile(item);
        return food == null ? null : food.definition();
    }

    public static void start(EntityPlayer player, ItemStack stack) {
        if (!handles(stack.getItem(), player) || !player.isEntityAlive()
            || player.isUsingItem()
            || stack != player.getCurrentEquippedItem()
            || stack.stackSize <= 0
            || stack.stackSize > stack.getMaxStackSize()) return;
        int duration = FoodUseRules.ORDINARY_FOOD_USE_TICKS;
        if (player.worldObj.isRemote) {
            // A03 does not stream every metabolism tick. Predict the animation, never a capacity veto or gain.
            if (!blockedByBody(player)) player.setItemInUse(stack, duration);
            return;
        }
        PlayerState owner = PlayerStateModule.get(player);
        State current = OrdinaryFood.current(owner, player.capabilities.isCreativeMode);
        if (current == null) return;
        OrdinaryFood food = profile(stack.getItem());
        FoodUseDefinition definition = food.bind(stack.getMaxStackSize());
        HeldStack held = new HeldStack(
            player.getUniqueID()
                .toString(),
            player.inventory.currentItem,
            Integer.toHexString(System.identityHashCode(stack)),
            0,
            definition.getItemId(),
            stack.getItemDamage() + "/" + Objects.hashCode(stack.getTagCompound()),
            stack.stackSize);
        FoodUseRules.BeginResult start = FoodUseRules.begin(definition, held, current, context(player));
        Session session = start.getSession();
        if (session == null) {
            if (player instanceof EntityPlayerMP && ((EntityPlayerMP) player).playerNetServerHandler != null
                && owner.allowFoodHint(player.worldObj.getTotalWorldTime())) {
                player.addChatMessage(
                    new ChatComponentTranslation(
                        "mne.food." + start.getReason()
                            .name()));
            }
            return;
        }
        FoodUseBridge meal = new FoodUseBridge(player, stack, owner, held, session);
        // Forge Start may cancel the use, change the duration or replace the held stack.
        player.setItemInUse(stack, duration);
        Access access = (Access) player;
        if (access.mitenewera$using(stack, duration) && meal.matches(player)) {
            access.mitenewera$meal(meal);
        } else if (player.isUsingItem()) {
            player.clearItemInUse();
        }
    }

    private static boolean canBreathe(EntityPlayer player) {
        return player.canBreatheUnderwater() || player.isPotionActive(Potion.waterBreathing);
    }

    public static boolean blockedByBody(EntityPlayer player) {
        return player.isInsideOfMaterial(Material.water) && !canBreathe(player)
            || player.isPotionActive(Potion.confusion);
    }

    private static Context context(EntityPlayer player) {
        // No verified dietary-curse provider on this branch.
        return new Context(
            player.isInsideOfMaterial(Material.water),
            canBreathe(player),
            player.isPotionActive(Potion.confusion),
            false,
            false,
            false,
            player.capabilities.isCreativeMode);
    }

    public boolean inSlot(int selected) {
        return slot == selected;
    }

    public boolean uses(ItemStack stack) {
        return original == stack;
    }

    // Reference equality and deep tag equality are authoritative, even on a fingerprint collision.
    private boolean matches(EntityPlayer player) {
        return player.isEntityAlive() && !player.worldObj.isRemote
            && player.dimension == dimension
            && PlayerStateModule.get(player) == owner
            && owner.getOwner() == player
            && inSlot(player.inventory.currentItem)
            && uses(player.getCurrentEquippedItem())
            && ItemStack.areItemStacksEqual(original, snapshot)
            && original.stackSize <= original.getMaxStackSize()
            && handles(original.getItem(), player);
    }

    public boolean advance(EntityPlayer player) {
        int remaining = FoodUseRules.ORDINARY_FOOD_USE_TICKS - session.getTicksUsed();
        if (remaining <= 0 || !((Access) player).mitenewera$using(original, remaining) || !matches(player))
            return false;
        State current = OrdinaryFood.current(owner, player.capabilities.isCreativeMode);
        return current != null && session.advance(held, current, context(player)) == Reason.ALLOWED;
    }

    public void interrupt() {
        session.interrupt();
    }

    // Forge's final Tick event can invalidate the active item after the player's update began.
    // Preflight before vanilla can invoke a different item's callback or announce a false Finish.
    public boolean ready(EntityPlayer player) {
        if (!((Access) player).mitenewera$using(original, 0) || !matches(player)) return false;
        State current = OrdinaryFood.current(owner, player.capabilities.isCreativeMode);
        return current != null && session.canFinish(held, current, context(player));
    }

    public static ItemStack finish(EntityPlayer player, ItemStack stack) {
        if (player.worldObj.isRemote) return stack;
        Access access = (Access) player;
        FoodUseBridge meal = access.mitenewera$meal();
        if (meal == null || !meal.uses(stack) || !access.mitenewera$using(stack, 0)) return stack;
        // Detach before any observable side effects, including inventory, snapshot and effect callbacks.
        access.mitenewera$meal(null);
        if (!meal.matches(player)) return stack;
        PlayerState owner = meal.owner;
        State current = OrdinaryFood.current(owner, player.capabilities.isCreativeMode);
        if (current == null) return stack;
        Completion completed = meal.session.finish(meal.held, current, context(player))
            .getCompletion();
        if (completed == null || !meal.matches(player)) return stack;

        boolean hadEnergy = owner.hasFoodEnergy();
        stack.stackSize -= completed.getConsumedCount();
        // EntityPlayer.onItemUseFinish owns removal of the last empty stack and the Forge Finish event.
        OrdinaryFood.apply(owner, completed);
        if (hadEnergy == owner.hasFoodEnergy() && player instanceof EntityPlayerMP
            && ((EntityPlayerMP) player).playerNetServerHandler != null) {
            PlayerStateNetwork.sendTo((EntityPlayerMP) player, owner);
        }
        for (EffectRequest effect : completed.getIntake()
            .getEffects()) {
            Potion potion = effect.getKind() == EffectKind.CONFUSION ? Potion.confusion : Potion.poison;
            player.addPotionEffect(new PotionEffect(potion.id, effect.getDuration(), effect.getAmplifier()));
        }
        if (stack.getItem() == Items.chicken && player.worldObj.rand.nextFloat() < .3f)
            player.addPotionEffect(new PotionEffect(Potion.poison.id, 400, 0));
        if (completed.getReturnedItemId() != null) {
            ItemStack bowl = new ItemStack(Items.bowl);
            if (stack.stackSize == 0) return bowl;
            if (!player.inventory.addItemStackToInventory(bowl)) player.dropPlayerItemWithRandomChoice(bowl, false);
        }
        return stack;
    }
}
