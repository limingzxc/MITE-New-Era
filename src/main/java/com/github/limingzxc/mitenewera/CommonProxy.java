package com.github.limingzxc.mitenewera;

import com.github.limingzxc.mitenewera.content.GravelItemMetadataHostCheck;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.content.R196ContentItemsHostCheck;
import com.github.limingzxc.mitenewera.content.R196GravelItemContent;
import com.github.limingzxc.mitenewera.content.R196GravelMaterialItemsHostCheck;
import com.github.limingzxc.mitenewera.harvest.HarvestHostCheck;
import com.github.limingzxc.mitenewera.harvest.drop.GravelHarvestHostCheck;
import com.github.limingzxc.mitenewera.inventory.FurnaceOutputPickupHostCheck;
import com.github.limingzxc.mitenewera.item.HighDurabilityTestItems;
import com.github.limingzxc.mitenewera.item.repair.VanillaRepairHostCheck;
import com.github.limingzxc.mitenewera.livestock.CowHideHostCheck;
import com.github.limingzxc.mitenewera.network.PlayerStateNetwork;
import com.github.limingzxc.mitenewera.player.PlayerCloneHostCheck;
import com.github.limingzxc.mitenewera.player.PlayerStateLoadHostCheck;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.action.GroundMovementHostCheck;
import com.github.limingzxc.mitenewera.player.action.PlayerEnergyMovementHostCheck;
import com.github.limingzxc.mitenewera.player.food.OrdinaryFoodHostCheck;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridgeHostCheck;
import com.github.limingzxc.mitenewera.player.nutrition.NutritionPersistenceHostCheck;
import com.github.limingzxc.mitenewera.player.progression.ProgressionHostCheck;
import com.github.limingzxc.mitenewera.testing.A01StartupHostCheck;
import com.github.limingzxc.mitenewera.testing.HostRuleTestCommand;
import com.github.limingzxc.mitenewera.testing.HostRuleTestRunner;
import com.github.limingzxc.mitenewera.testing.HostTestAutomation;
import com.github.limingzxc.mitenewera.world.time.WorldClockHostCheck;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;

public class CommonProxy {

    public void preInit(FMLPreInitializationEvent event) {
        MiteNewEra.LOG.info("{} {} initializing", MiteNewEra.NAME, Tags.VERSION);
        R196ContentItems.register();
        R196GravelItemContent.configure();
        HighDurabilityTestItems.registerIfEnabled();
    }

    public void init(FMLInitializationEvent event) {
        PlayerStateModule.registerCommon();
        PlayerStateNetwork.registerServerHandlers();
        HostRuleTestRunner.register(new A01StartupHostCheck());
        HostRuleTestRunner.register(new VanillaRepairHostCheck());
        HostRuleTestRunner.register(new R196ContentItemsHostCheck());
        HostRuleTestRunner.register(new R196GravelMaterialItemsHostCheck());
        HostRuleTestRunner.register(new GravelItemMetadataHostCheck());
        HostRuleTestRunner.register(new GravelHarvestHostCheck());
        HostRuleTestRunner.register(new CowHideHostCheck());
        HostRuleTestRunner.register(new FurnaceOutputPickupHostCheck());
        HostRuleTestRunner.register(new ProgressionHostCheck());
        HostRuleTestRunner.register(new WorldClockHostCheck());
        HostRuleTestRunner.register(new PlayerCloneHostCheck());
        HostRuleTestRunner.register(new PlayerStateLoadHostCheck());
        HostRuleTestRunner.register(new NutritionPersistenceHostCheck());
        HostRuleTestRunner.register(new FoodStatsBridgeHostCheck());
        HostRuleTestRunner.register(new PlayerEnergyMovementHostCheck());
        HostRuleTestRunner.register(new OrdinaryFoodHostCheck());
        HostRuleTestRunner.register(new GroundMovementHostCheck());
        HostRuleTestRunner.register(new HarvestHostCheck());
    }

    public void postInit(FMLPostInitializationEvent event) {}

    public void serverStarting(FMLServerStartingEvent event) {
        if (Boolean.getBoolean("mitenewera.enableHostTests")) {
            event.registerServerCommand(new HostRuleTestCommand());
        }
        HighDurabilityTestItems.registerCommand(event);
    }

    public void serverStarted() {
        HostTestAutomation.runIfEnabled();
    }

    public void serverStopped() {
        PlayerStateModule.resetServerState();
    }
}
