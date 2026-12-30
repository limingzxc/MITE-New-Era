package com.github.limingzxc.mitenewera.livestock;

import static com.github.limingzxc.mitenewera.testing.SurvivalFixture.require;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDropsEvent;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.SurvivalFixture;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

public final class SheepHuntHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "G03-01-sheep-hunt";
    }

    private EntitySheep candidate;
    private final List<ItemStack> observed = new ArrayList<>();
    private int events;
    private boolean cancel;

    @SubscribeEvent
    public void drops(LivingDropsEvent event) {
        if (event.entity != candidate) return;
        events++;
        for (EntityItem drop : event.drops) observed.add(
            drop.getEntityItem()
                .copy());
        if (cancel) event.setCanceled(true);
    }

    @Override
    public void verify(HostTestContext context) {
        try (SurvivalFixture f = new SurvivalFixture(context)) {
            MinecraftForge.EVENT_BUS.register(this);
            try {
                boolean wool = false, hide = false;
                for (int i = 0; i < 24; i++) {
                    candidate = new EntitySheep(f.world);
                    candidate.setPosition(f.x + .5, f.y, f.z + .5);
                    candidate.setFleeceColor(7);
                    if (i == 0) candidate.setGrowingAge(-50);
                    if (i == 1) candidate.setSheared(true);
                    if (i == 2) candidate.setFire(5);
                    float hydration = i == 3 ? .249f : .25f;
                    SheepHunt.save(candidate, new LivestockWellness(.9f, hydration, .8f));
                    NBTTagCompound record = new NBTTagCompound();
                    candidate.writeToNBT(record);
                    EntitySheep copy = new EntitySheep(f.world);
                    copy.readFromNBT(record);
                    require(
                        SheepHunt.read(copy)
                            .getWater() == hydration,
                        "Sheep lost water on save");
                    candidate.getRNG()
                        .setSeed(i * 313L);
                    candidate.setHealth(1);
                    cancel = i == 4;
                    f.spawned = 0;
                    events = 0;
                    observed.clear();
                    f.player.attackTargetEntityWithCurrentItem(candidate);
                    f.player.attackTargetEntityWithCurrentItem(candidate);
                    require(events == 1 && (cancel ? 0 : observed.size()) == f.spawned, "Death or drops repeated");
                    int meat = 0, cloth = 0, leather = 0;
                    for (ItemStack stack : observed) {
                        require(stack.stackSize == 1, "Unexpected animal stack");
                        if (stack.getItem() == Item.getItemFromBlock(Blocks.wool)) {
                            require(i != 1 && i != 2 && stack.getItemDamage() == 7, "Ineligible or wrong wool");
                            cloth++;
                        } else if (stack.getItem() == Items.leather) leather++;
                        else {
                            require(
                                stack.getItem() == (i == 2 ? EarlyContent.COOKED_LAMB : EarlyContent.LAMB),
                                "Wrong chop");
                            meat++;
                        }
                    }
                    wool |= cloth == 1;
                    hide |= leather == 1;
                    require(
                        cloth <= 1 && leather <= 1
                            && meat == (i == 0 || i == 3 ? 0 : 1)
                            && (i != 0 || observed.isEmpty()),
                        "Child, wellness or duplicated output " + i);
                }
                require(wool && hide, "Wild fleece and leather unreachable");
            } finally {
                MinecraftForge.EVENT_BUS.unregister(this);
                candidate = null;
                observed.clear();
            }
        }
    }
}
