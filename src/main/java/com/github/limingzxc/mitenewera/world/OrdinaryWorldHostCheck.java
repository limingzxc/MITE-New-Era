package com.github.limingzxc.mitenewera.world;

import static com.github.limingzxc.mitenewera.testing.SurvivalFixture.require;

import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.GameRules;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.harvest.EarlyHarvest;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.SurvivalFixture;

public final class OrdinaryWorldHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "A00-02-ordinary-world";
    }

    @Override
    public void verify(HostTestContext context) {
        require(context.getWorld().difficultySetting == EnumDifficulty.HARD, "Dedicated survival did not select hard");
        GameRules rules = new GameRules();
        for (String rule : rules.getRules()) {
            Boolean expected = OrdinaryPreset.forcedRule(rule);
            if (expected == null) continue;
            String opposite = Boolean.toString(!expected);
            rules.setOrCreateGameRule(rule, opposite);
            require(
                rules.getGameRuleBooleanValue(rule) == expected && opposite.equals(rules.getGameRuleStringValue(rule)),
                "Read override changed storage or ignored ordinary preset " + rule);
        }
        rules.setOrCreateGameRule("extension", "false");
        require(!rules.getGameRuleBooleanValue("extension"), "Unrelated Forge rule changed");
        rules.setOrCreateGameRule("extension", "true");
        require(rules.getGameRuleBooleanValue("extension"), "Unrelated Forge rule locked");
        String food = System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
        String xp = System.clearProperty(ProgressionBridge.ENABLE_PROPERTY);
        try {
            require(FoodStatsBridge.isEnabled() && ProgressionBridge.isEnabled(), "New survival bridges are off");
            System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "false");
            System.setProperty(ProgressionBridge.ENABLE_PROPERTY, "false");
            require(!FoodStatsBridge.isEnabled() && !ProgressionBridge.isEnabled(), "Explicit off ignored");
        } finally {
            restore(FoodStatsBridge.ENABLE_PROPERTY, food);
            restore(ProgressionBridge.ENABLE_PROPERTY, xp);
        }
        require(
            !OrdinaryPreset.villageEligible(59, 16) && !OrdinaryPreset.villageEligible(60, 15)
                && OrdinaryPreset.villageEligible(60, 16),
            "Village day and iron gate");
        try (SurvivalFixture f = new SurvivalFixture(context)) {
            f.block(Blocks.gravel, 0);
            ItemStack shovel = EarlyContent.SHOVEL.crafted(2);
            f.equip(shovel);
            require(
                shovel.getMaxDamage() == 400 && EarlyHarvest.preview(Blocks.gravel, f.world, f.x, f.y, f.z, f.player)
                    .getCalculatedProgress() == 1f / (.6f / 5f) / 512f,
                "Shovel strength on gravel");
            require(
                f.manager.tryHarvestBlock(f.x, f.y, f.z) && shovel.getItemDamage() == 30 && f.spawned == 1,
                "Shovel yield and wear");
            f.block(Blocks.log, 1);
            require(!f.manager.tryHarvestBlock(f.x, f.y, f.z), "Shovel became an axe");
            ItemStack axe = EarlyContent.AXE.crafted(2);
            f.equip(axe);
            require(
                axe.getMaxDamage() == 1200 && f.manager.tryHarvestBlock(f.x, f.y, f.z) && axe.getItemDamage() == 120,
                "Full axe wear");
            f.block(Blocks.tallgrass, 1);
            f.equip(null);
            require(
                EarlyHarvest.preview(Blocks.tallgrass, f.world, f.x, f.y, f.z, f.player)
                    .getCalculatedProgress() == 1f / .03f / 512f,
                "Ordinary grass must take 16 steps at base strength");
            require(
                new ItemStack(Blocks.planks).getMaxStackSize() == 8 && new ItemStack(Blocks.log).getMaxStackSize() == 4
                    && new ItemStack(Blocks.torch).getMaxStackSize() == 16,
                "Survival stack profile");
        }
    }

    private static void restore(String key, String value) {
        if (value == null) System.clearProperty(key);
        else System.setProperty(key, value);
    }
}
