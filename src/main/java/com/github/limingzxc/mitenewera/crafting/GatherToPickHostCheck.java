package com.github.limingzxc.mitenewera.crafting;

import static com.github.limingzxc.mitenewera.testing.SurvivalFixture.require;

import net.minecraft.block.Block;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.SurvivalFixture;

/**
 * D06-03. A finite resource fixture, not a generated-world playthrough. The player starts empty.
 * Use actual harvest intervals and pick up the EntityItems intercepted by SurvivalFixture.
 */
public final class GatherToPickHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "D06-03-gather-to-pick";
    }

    @Override
    public void verify(HostTestContext context) {
        try (SurvivalFixture f = new SurvivalFixture(context)) {
            new Gathering(f, false).run();
        }
        try (SurvivalFixture f = new SurvivalFixture(context)) {
            new Gathering(f, true).run();
        }
    }

    private static final class Gathering extends FirstPickHostCheck.Route {

        final boolean useShovels;
        int cows, meals, leaves, gravel, seams, pulses, shovels, assisted;
        boolean built;
        final Item stone = Item.getItemFromBlock(Blocks.gravel);

        Gathering(SurvivalFixture fixture, boolean useShovels) {
            super(fixture);
            this.useShovels = useShovels;
        }

        void run() {
            require(p.inventory.getFirstEmptyStack() == 0 && f.state.hasFoodEnergy(), "Not a fresh player");
            for (ItemStack item : p.inventory.mainInventory) require(item == null, "Inventory was seeded");
            while (f.count(Items.leather) < 2 || f.count(Items.beef) < 2) hunt();
            while (f.count(Items.stick) < 4) {
                require(++leaves <= 800, "No sticks from natural leaves");
                provision();
                emptyHand();
                f.block(Blocks.leaves, 0);
                require(harvest() && f.spawned <= 1, "Leaf event count");
                collectDrops();
            }
            while (f.count(nugget) < 36) {
                require(++gravel <= 2500, "Insufficient copper in bounded gravel sequence");
                provision();
                if (useShovels && !built && f.count(chip) >= 8) {
                    makeBench();
                    closeBench();
                    built = true;
                }
                if (built && f.count(EarlyContent.SHOVEL) == 0 && (f.count(Items.flint) > 0 || f.count(chip) >= 4)) {
                    openBench(1);
                    resupply();
                    closeBench();
                    provision();
                }
                if (f.count(stone) > 0) {
                    select(stone);
                    ItemStack stack = p.getHeldItem();
                    require(
                        stack.tryPlaceItemIntoWorld(p, f.world, f.x, f.y - 1, f.z, 1, .5f, 1, .5f)
                            && f.world.getBlock(f.x, f.y, f.z) == Blocks.gravel,
                        "Re-place gravel");
                    if (stack.stackSize == 0) f.equip(null);
                    f.spawned = 0;
                    f.drops.clear();
                } else {
                    seams++;
                    f.block(Blocks.gravel, 0);
                }
                boolean shovel = f.count(EarlyContent.SHOVEL) > 0;
                if (shovel) select(EarlyContent.SHOVEL);
                else emptyHand();
                int before = f.count(nugget);
                int start = pulses;
                require(harvest() && f.spawned == 1 && f.drop.stackSize == 1, "Single gravel drop");
                require(pulses - start == (shovel ? 61 : 307), "Wrong charged gravel duration");
                if (shovel) {
                    int uses = ++assisted % 14;
                    require(
                        uses == 0 ? p.getHeldItem() == null
                            : p.getHeldItem()
                                .getItemDamage() == 30 * uses,
                        "Shovel lifetime or wear");
                }
                collectDrops();
                require(f.count(nugget) == before + (f.drop.getItem() == nugget ? 1 : 0), "Duplicate nugget");
            }
            require(meals > 0 && gravel > seams, "Missing meals or ordinary returns");
            provision();
            require(f.count(ingot) == 0 && f.count(EarlyContent.PICK) == 0, "Premature copper output");
            if (useShovels) {
                require(built && shovels > 1 && assisted > 14, "Shovel path was skipped");
                openBench(1);
                if (f.count(EarlyContent.HATCHET) == 0) hatchet();
                if (f.count(Items.stick) == 0) {
                    cutPlanks();
                    craft(448, Items.stick, 4, plank, null, null, plank);
                }
                makeMetalTools();
            } else makePick();
            require(f.count(nugget) == 0 && f.count(ingot) == 0 && f.count(EarlyContent.PICK) == 1, "Metal balance");
            f.block(Blocks.diamond_ore, 0);
            require(
                !f.manager.tryHarvestBlock(f.x, f.y, f.z) && p.getHeldItem()
                    .getItemDamage() == 370,
                "Rejoined copper pick mined diamond");
            f.block(Blocks.coal_ore, 0);
            require(
                harvest() && f.spawned == 1
                    && f.drop.getItem() == Items.coal
                    && p.getHeldItem()
                        .getItemDamage() == 490,
                "Continued mining after player load");
            collectDrops();
            MiteNewEra.LOG.info(
                "D06-03 cows={} meals={} leaves={} gravel={} newGravel={} miningUpdates={} shovels={} assisted={} pick=490/4800",
                cows,
                meals,
                leaves,
                gravel,
                seams,
                pulses,
                shovels,
                assisted);
        }

        void fiber() {
            if (f.count(EarlyContent.SINEW) > 0) return;
            while (f.count(Items.leather) < 2) hunt();
            craft(491, EarlyContent.SINEW, 4, Items.leather);
        }

        void flint() {
            if (f.count(Items.flint) == 0) craft(305, Items.flint, 1, chip, chip, null, chip, chip);
        }

        void hatchet() {
            flint();
            fiber();
            craft(300, EarlyContent.HATCHET, 1, Items.flint, Items.stick, null, EarlyContent.SINEW, Items.stick);
        }

        void resupply() {
            if (f.count(Items.stick) < 5) {
                if (f.count(plank) < 2) {
                    if (f.count(EarlyContent.HATCHET) == 0) hatchet();
                    cutPlanks();
                }
                craft(448, Items.stick, 4, plank, null, null, plank);
            }
            if (f.count(Items.flint) == 0 && f.count(chip) < 4) return;
            flint();
            fiber();
            craft(
                213,
                EarlyContent.SHOVEL,
                1,
                Items.flint,
                null,
                null,
                Items.stick,
                null,
                null,
                Items.stick,
                EarlyContent.SINEW);
            shovels++;
        }

        @Override
        void tick() {
            super.tick();
            p.getFoodStats()
                .onUpdate(p);
        }

        void provision() {
            if (f.state.getSatiation() + f.state.getNutrition() > 5) return;
            if (f.count(Items.beef) == 0) hunt();
            select(Items.beef);
            int before = f.count(Items.beef);
            f.manager.tryUseItem(p, f.world, p.getHeldItem());
            require(p.isUsingItem(), "Beef use refused");
            for (int i = 0; i < 32; i++) {
                f.next();
                p.setPosition(f.x + .5, f.y, f.z + 2.5);
                p.motionX = p.motionY = p.motionZ = 0;
                p.onUpdateEntity();
            }
            p.setPosition(f.x + .5, f.y, f.z + 2.5);
            p.fallDistance = 0;
            p.onGround = true;
            require(
                f.count(Items.beef) == before - 1 && f.state.getSatiation() + f.state.getNutrition() >= 9,
                "Meal did not replenish both reserves");
            meals++;
        }

        void hunt() {
            require(++cows <= 250, "No food from cattle");
            emptyHand();
            EntityCow cow = new EntityCow(f.world);
            cow.setPosition(f.x + 1.5, f.y, f.z + .5);
            cow.getRNG()
                .setSeed(3000L + cows);
            f.drops.clear();
            for (int hit = 0; hit < 24 && cow.isEntityAlive(); hit++) {
                // Isolate spaced attacks without ticking the AI or moving the victim.
                cow.hurtResistantTime = 0;
                p.attackTargetEntityWithCurrentItem(cow);
                for (int n = 0; n < 11; n++) metabolism();
            }
            require(!cow.isEntityAlive() && !f.drops.isEmpty(), "No cow death drops");
            int hides = f.count(Items.leather), beef = f.count(Items.beef);
            collectDrops();
            require(f.count(Items.leather) > hides && f.count(Items.beef) > beef, "Cow loot missing");
        }

        void metabolism() {
            f.next();
            p.getFoodStats()
                .onUpdate(p);
        }

        @Override
        boolean harvest() {
            Block target = f.world.getBlock(f.x, f.y, f.z);
            require(target != Blocks.air && f.state.hasFoodEnergy(), "Invalid mining start");
            f.manager.onBlockClicked(f.x, f.y, f.z, 1);
            f.manager.uncheckedTryHarvestBlock(f.x, f.y, f.z);
            require(f.world.getBlock(f.x, f.y, f.z) == target, "Early FINISH granted a block");
            for (int i = 0; i < 400 && !f.world.isAirBlock(f.x, f.y, f.z); i++) {
                metabolism();
                pulses++;
                f.manager.updateBlockRemoving();
            }
            return f.world.isAirBlock(f.x, f.y, f.z);
        }

        @Override
        void give(Item item, int count) {
            throw new AssertionError("Direct grant in gathered route");
        }
    }
}
