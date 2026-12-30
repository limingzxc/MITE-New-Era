package com.github.limingzxc.mitenewera.player.action;

import static com.github.limingzxc.mitenewera.testing.SurvivalFixture.require;

import net.minecraft.entity.item.EntityBoat;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.SurvivalFixture;

import cpw.mods.fml.common.gameevent.TickEvent;

public final class LaborHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "B06-11-survival-labor";
    }

    @Override
    public void verify(HostTestContext context) {
        try (SurvivalFixture f = new SurvivalFixture(context)) {
            ItemStack log = new ItemStack(Blocks.log, 2);
            f.equip(log);
            f.state.setFoodState(0, 0, 0, 0, 0, 0);
            require(
                !place(log, f) && f.world.isAirBlock(f.x, f.y, f.z) && log.stackSize == 2,
                "Empty-energy placement");
            f.state.setFoodState(1, 0, 0, 0, 0, 0);
            f.cancel = true;
            require(
                !place(log, f) && f.world.isAirBlock(f.x, f.y, f.z) && log.stackSize == 2 && f.state.getHunger() == 0,
                "Cancelled fee");
            f.cancel = false;
            require(place(log, f) && log.stackSize == 1 && f.state.getHunger() == 1.2f, "Accepted log fee");
            GroundMovementBridge.Continuous costs = new GroundMovementBridge.Continuous();
            TickEvent.PlayerTickEvent tick = new TickEvent.PlayerTickEvent(TickEvent.Phase.END, f.player);
            ItemStack bow = new ItemStack(Items.bow);
            f.equip(bow);
            f.player.setItemInUse(bow, 20);
            costs.playerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.START, f.player));
            costs.playerTick(tick);
            f.player.clearItemInUse();
            require(f.state.getHunger() == 1.2f + .01f, "Draw duration");
            f.player.ridingEntity = new EntityBoat(f.world);
            f.player.moveForward = -.5f;
            costs.playerTick(tick);
            f.player.ridingEntity = null;
            require(f.state.getHunger() == 1.2f + .01f + .005f, "Rowing magnitude");
            f.state.setFoodState(1, 1, 0, 0, 0, 0);
            f.block(Blocks.water, 0);
            f.world.setBlock(f.x, f.y + 1, f.z, Blocks.water, 0, 2);
            f.player.setPosition(f.x + .5, f.y, f.z + .5);
            GroundMovementBridge.acceptedMove(f.player, f.player.posX - .6, f.y - .8, f.player.posZ, false);
            require(f.state.getHunger() == .015f, "Submerged path should use 3D length once");
            f.world.setBlockToAir(f.x, f.y + 1, f.z);
            f.world.setBlock(f.x + 1, f.y, f.z, Blocks.stone, 0, 2);
            f.block(Blocks.ladder, 4);
            f.state.setFoodState(1, 1, 0, 0, 0, 0);
            GroundMovementBridge.acceptedMove(f.player, f.player.posX, f.y - .5, f.player.posZ, false);
            GroundMovementBridge.acceptedMove(f.player, f.player.posX, f.y + .5, f.player.posZ, false);
            require(f.state.getHunger() == .05f, "Ladder charged downward or ground cost");
        }
    }

    private static boolean place(ItemStack stack, SurvivalFixture f) {
        return stack.tryPlaceItemIntoWorld(f.player, f.world, f.x, f.y - 1, f.z, 1, .5f, 1, .5f);
    }
}
