package com.github.limingzxc.mitenewera.player.food;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraftforge.event.entity.player.PlayerUseItemEvent;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Completion;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.FoodUseDefinition;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.HeldStack;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Reason;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Session;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.EffectRequest;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Ordinary host foods with known intake values. Only the server owns sessions and commits the resulting stack. */
public final class RepresentativeFoodUse {

    private static final RepresentativeFoodProfiles PROFILES = new RepresentativeFoodProfiles(
        Items.apple.getItemStackLimit(),
        Items.bread.getItemStackLimit(),
        Items.cooked_beef.getItemStackLimit(),
        Items.wheat_seeds.getItemStackLimit(),
        Items.bowl.getItemStackLimit());
    // An entity clone receives a fresh state owner. Discarded owners cannot resume a previous use.
    private static final Map<PlayerState, Use> ACTIVE = new WeakHashMap<>();

    public static boolean handles(Item item) {
        return profile(item) != null;
    }

    private static FoodUseDefinition profile(Item item) {
        if (!FoodStatsBridge.isEnabled()) return null;
        if (item == Items.apple) return PROFILES.apple;
        if (item == Items.bread) return PROFILES.bread;
        if (item == Items.cooked_beef) return PROFILES.cookedBeef;
        if (item == Items.wheat_seeds) return PROFILES.seeds;
        if (item == Items.mushroom_stew) return PROFILES.mushroomStew;
        return null;
    }

    public static void begin(EntityPlayer player, ItemStack stack) {
        if (stack == null || stack.stackSize <= 0
            || stack != player.getCurrentEquippedItem()
            || player.isUsingItem()
            || !player.isEntityAlive()) return;

        FoodUseDefinition profile = profile(stack.getItem());
        if (profile == null) return;
        PlayerState state = PlayerStateModule.getOrCreate(player);
        HeldStack held = new HeldStack(
            player.getUniqueID()
                .toString(),
            player.inventory.currentItem,
            Integer.toString(System.identityHashCode(stack)),
            0,
            profile.getItemId(),
            stack.getItemDamage() + "/" + stack.getTagCompound(),
            stack.stackSize);
        Session session = FoodUseRules.begin(profile, held, food(player, state), context(player))
            .getSession();
        if (session == null) return;
        // Forge Start can veto this action. A client predicts the animation only.
        Use use = player.worldObj.isRemote ? null : new Use(player, stack, held, session);
        player.setItemInUse(stack, FoodUseRules.ORDINARY_FOOD_USE_TICKS);
        if (use != null && player.isUsingItem()) ACTIVE.put(state, use);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void tick(PlayerUseItemEvent.Tick event) {
        EntityPlayer player = event.entityPlayer;
        if (player.worldObj.isRemote || !handles(event.item.getItem())) return;
        PlayerState state = PlayerStateModule.get(player);
        Use use = ACTIVE.get(state);
        if (event.isCanceled() || use == null
            || !use.matches(player, event.item)
            || event.duration != FoodUseRules.ORDINARY_FOOD_USE_TICKS - use.session.getTicksUsed()
            || use.session.advance(use.held, food(player, state), context(player)) != Reason.ALLOWED) {
            // Forge 1.7.10 invokes onItemUseFinish even for a cancelled Tick. Invalidate first.
            ACTIVE.remove(state);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(receiveCanceled = true)
    public void stop(PlayerUseItemEvent.Stop event) {
        if (!event.entityPlayer.worldObj.isRemote) ACTIVE.remove(PlayerStateModule.get(event.entityPlayer));
    }

    public static ItemStack finish(EntityPlayer player, ItemStack stack) {
        if (player.worldObj.isRemote) return stack;
        PlayerState state = PlayerStateModule.get(player);
        Use use = ACTIVE.remove(state);
        if (use == null || !use.matches(player, stack)) return stack;
        Completion plan = use.session.finish(use.held, food(player, state), context(player))
            .getCompletion();
        if (plan == null) return stack;
        // Forge installs the returned stack in the held slot. Never insert a second bowl into the inventory.
        ItemStack result = stack;
        if (plan.getReturnedItemId() != null) {
            if (!RepresentativeFoodProfiles.BOWL.equals(plan.getReturnedItemId())
                || stack.getItem() != Items.mushroom_stew
                || stack.stackSize != 1
                || plan.getConsumedCount() != 1) return stack;
            result = new ItemStack(Items.bowl);
        }
        LongTermNutritionRules.State nutrients = plan.getIntake()
            .getState();
        state.setFoodState(
            plan.getSatiation(),
            plan.getNutrition(),
            state.getHunger(),
            state.getNutritionOnlyHunger(),
            state.getHealProgress(),
            state.getStarveProgress());
        state.setLongTermNutrition(nutrients.getProtein(), nutrients.getEssentialFat(), nutrients.getPhytonutrients());
        state.setInsulinResistance(
            nutrients.getInsulinResistance(),
            nutrients.getResistanceTier()
                .ordinal());
        stack.stackSize -= plan.getConsumedCount();
        for (EffectRequest effect : plan.getIntake()
            .getEffects()) {
            Potion potion = effect.getKind() == LongTermNutritionRules.EffectKind.CONFUSION ? Potion.confusion
                : Potion.poison;
            player.addPotionEffect(new PotionEffect(potion.id, effect.getDuration(), effect.getAmplifier()));
        }
        player.worldObj.playSoundAtEntity(player, "random.burp", 0.5F, 0.9F + player.worldObj.rand.nextFloat() * 0.1F);
        return result;
    }

    private static FoodUseRules.State food(EntityPlayer player, PlayerState state) {
        return new FoodUseRules.State(
            state.getSatiation(),
            state.getNutrition(),
            ProgressionBridge.capacity(player),
            state.getLongTermNutritionState());
    }

    private static FoodUseRules.Context context(EntityPlayer player) {
        return new FoodUseRules.Context(
            player.isInsideOfMaterial(Material.water),
            player.canBreatheUnderwater() || player.isPotionActive(Potion.waterBreathing),
            player.isPotionActive(Potion.confusion),
            false,
            false,
            false,
            player.capabilities.isCreativeMode);
    }

    private static final class Use {

        final ItemStack original;
        final ItemStack snapshot;
        final int slot;
        final int dimension;
        final HeldStack held;
        final Session session;

        Use(EntityPlayer player, ItemStack stack, HeldStack held, Session session) {
            original = stack;
            snapshot = stack.copy();
            slot = player.inventory.currentItem;
            dimension = player.dimension;
            this.held = held;
            this.session = session;
        }

        boolean matches(EntityPlayer player, ItemStack stack) {
            return player.isEntityAlive() && player.isUsingItem()
                && player.dimension == dimension
                && player.inventory.currentItem == slot
                && player.getCurrentEquippedItem() == original
                && stack == original
                && ItemStack.areItemStacksEqual(snapshot, stack);
        }
    }
}
