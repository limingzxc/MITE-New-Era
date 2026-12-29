package com.github.limingzxc.mitenewera;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.content.GravelItemMetadataHostCheck;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.content.R196ContentItemsHostCheck;
import com.github.limingzxc.mitenewera.content.R196GravelItemContent;
import com.github.limingzxc.mitenewera.content.R196GravelMaterialItemsHostCheck;
import com.github.limingzxc.mitenewera.crafting.EarlyCraftingItems;
import com.github.limingzxc.mitenewera.crafting.TimedCrafting;
import com.github.limingzxc.mitenewera.crafting.ToolBench;
import com.github.limingzxc.mitenewera.furnace.FurnaceBlock;
import com.github.limingzxc.mitenewera.furnace.FurnaceMenu;
import com.github.limingzxc.mitenewera.furnace.SurvivalFurnace;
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

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.network.IGuiHandler;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.registry.GameRegistry;

public class CommonProxy implements IGuiHandler {

    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id == FurnaceBlock.GUI && world.getTileEntity(x, y, z) instanceof SurvivalFurnace)
            return new FurnaceMenu(player.inventory, (SurvivalFurnace) world.getTileEntity(x, y, z));
        if (id == ToolBench.GUI && world.getBlock(x, y, z) == EarlyContent.BENCH)
            return new ToolBench.Menu(player.inventory, world, x, y, z);
        return null;
    }

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        return null;
    }

    public void preInit(FMLPreInitializationEvent event) {
        MiteNewEra.LOG.info("{} {} initializing", MiteNewEra.NAME, Tags.VERSION);
        R196ContentItems.register();
        EarlyContent.register();
        GameRegistry.registerWorldGenerator(new com.github.limingzxc.mitenewera.world.ore.EarlyDeposits(), 0);
        EarlyCraftingItems.bind();
        R196GravelItemContent.configure();
        HighDurabilityTestItems.registerIfEnabled();
    }

    public void init(FMLInitializationEvent event) {
        NetworkRegistry.INSTANCE.registerGuiHandler(MiteNewEra.instance, this);
        FMLCommonHandler.instance()
            .bus()
            .register(new TimedCrafting.Ticks());
        FMLCommonHandler.instance()
            .bus()
            .register(new com.github.limingzxc.mitenewera.player.action.GroundMovementBridge.Continuous());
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
        HostRuleTestRunner.register(new com.github.limingzxc.mitenewera.harvest.drop.OreProvenanceHostCheck());
        HostRuleTestRunner.register(new com.github.limingzxc.mitenewera.livestock.SheepHuntHostCheck());
        HostRuleTestRunner.register(new com.github.limingzxc.mitenewera.world.OrdinaryWorldHostCheck());
        HostRuleTestRunner.register(new com.github.limingzxc.mitenewera.world.ore.EarlyDepositsHostCheck());
        HostRuleTestRunner.register(new com.github.limingzxc.mitenewera.world.time.SleepHostCheck());
        HostRuleTestRunner.register(new com.github.limingzxc.mitenewera.player.combat.CombatHostCheck());
        HostRuleTestRunner.register(new com.github.limingzxc.mitenewera.player.progression.RespawnHostCheck());
        HostRuleTestRunner.register(new com.github.limingzxc.mitenewera.player.action.LaborHostCheck());
        HostRuleTestRunner.register(new com.github.limingzxc.mitenewera.world.agriculture.WheatHostCheck());
        HostRuleTestRunner.register(new com.github.limingzxc.mitenewera.harvest.EarlyHarvestHostCheck());
        HostRuleTestRunner.register(new com.github.limingzxc.mitenewera.furnace.SurvivalFurnaceHostCheck());
        HostRuleTestRunner.register(new com.github.limingzxc.mitenewera.crafting.FirstPickHostCheck());
        HostRuleTestRunner.register(new com.github.limingzxc.mitenewera.crafting.GatherToPickHostCheck());
        HostRuleTestRunner.register(new com.github.limingzxc.mitenewera.crafting.CraftBoundaryHostCheck());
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
