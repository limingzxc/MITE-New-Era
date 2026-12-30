package com.github.limingzxc.mitenewera;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;

import com.github.limingzxc.mitenewera.combat.CombatCostHostCheck;
import com.github.limingzxc.mitenewera.combat.CombatHostCheck;
import com.github.limingzxc.mitenewera.combat.GhoulHostCheck;
import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.content.GravelItemMetadataHostCheck;
import com.github.limingzxc.mitenewera.content.GravelMaterialRegistrationCheck;
import com.github.limingzxc.mitenewera.content.MaterialRegistrationCheck;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.content.R196ContentItemsHostCheck;
import com.github.limingzxc.mitenewera.content.R196GravelItemContent;
import com.github.limingzxc.mitenewera.content.R196GravelMaterialItemsHostCheck;
import com.github.limingzxc.mitenewera.core.LaunchMode;
import com.github.limingzxc.mitenewera.crafting.EarlyCraftingItems;
import com.github.limingzxc.mitenewera.crafting.TimedCrafting;
import com.github.limingzxc.mitenewera.crafting.ToolBench;
import com.github.limingzxc.mitenewera.crafting.trial.InstantMetalHostCheck;
import com.github.limingzxc.mitenewera.crafting.trial.MaterialCraftingHostCheck;
import com.github.limingzxc.mitenewera.crafting.trial.TimedPlanksHostCheck;
import com.github.limingzxc.mitenewera.crafting.trial.TimedSticksHostCheck;
import com.github.limingzxc.mitenewera.crafting.trial.TrialCrafting;
import com.github.limingzxc.mitenewera.crafting.trial.TrialCraftingHostCheck;
import com.github.limingzxc.mitenewera.crafting.trial.TrialRepairHostCheck;
import com.github.limingzxc.mitenewera.furnace.FurnaceBlock;
import com.github.limingzxc.mitenewera.furnace.FurnaceMenu;
import com.github.limingzxc.mitenewera.furnace.SurvivalFurnace;
import com.github.limingzxc.mitenewera.harvest.HarvestHostCheck;
import com.github.limingzxc.mitenewera.harvest.LayeredHardnessHostCheck;
import com.github.limingzxc.mitenewera.harvest.MiningCostHostCheck;
import com.github.limingzxc.mitenewera.harvest.OreBlocks;
import com.github.limingzxc.mitenewera.harvest.OreHardnessHostCheck;
import com.github.limingzxc.mitenewera.harvest.SurvivalHarvestEvents;
import com.github.limingzxc.mitenewera.harvest.drop.CopperIngotHostCheck;
import com.github.limingzxc.mitenewera.harvest.drop.GravelDropHostCheck;
import com.github.limingzxc.mitenewera.harvest.drop.GravelHarvestHostCheck;
import com.github.limingzxc.mitenewera.harvest.drop.GravelItemHostCheck;
import com.github.limingzxc.mitenewera.harvest.drop.TallGrassHostCheck;
import com.github.limingzxc.mitenewera.inventory.FurnaceOutputPickupHostCheck;
import com.github.limingzxc.mitenewera.item.HighDurabilityTestItems;
import com.github.limingzxc.mitenewera.item.damage.CopperPickaxeItem;
import com.github.limingzxc.mitenewera.item.damage.CopperToolEvents;
import com.github.limingzxc.mitenewera.item.damage.CopperWear;
import com.github.limingzxc.mitenewera.item.damage.CopperWearHostCheck;
import com.github.limingzxc.mitenewera.item.repair.AnvilWearNbtHostCheck;
import com.github.limingzxc.mitenewera.item.repair.CopperBypassHostCheck;
import com.github.limingzxc.mitenewera.item.repair.CopperPickaxeRepairAdapterHostCheck;
import com.github.limingzxc.mitenewera.item.repair.CopperRepairHostCheck;
import com.github.limingzxc.mitenewera.item.repair.StickBypassHostCheck;
import com.github.limingzxc.mitenewera.item.repair.VanillaRepairHostCheck;
import com.github.limingzxc.mitenewera.item.repair.WoodBypassHostCheck;
import com.github.limingzxc.mitenewera.livestock.CowHideHostCheck;
import com.github.limingzxc.mitenewera.network.PlayerStateNetwork;
import com.github.limingzxc.mitenewera.player.PlayerCloneHostCheck;
import com.github.limingzxc.mitenewera.player.PlayerStateLoadHostCheck;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.action.GroundMovementHostCheck;
import com.github.limingzxc.mitenewera.player.action.JumpCostHostCheck;
import com.github.limingzxc.mitenewera.player.action.MovementCostBridge;
import com.github.limingzxc.mitenewera.player.action.MovementCostHostCheck;
import com.github.limingzxc.mitenewera.player.action.MovementEnergyHostCheck;
import com.github.limingzxc.mitenewera.player.action.PlacementCostHostCheck;
import com.github.limingzxc.mitenewera.player.action.PlayerEnergyMovementHostCheck;
import com.github.limingzxc.mitenewera.player.action.RowingCostHostCheck;
import com.github.limingzxc.mitenewera.player.effect.AbsorptionHostCheck;
import com.github.limingzxc.mitenewera.player.effect.PlayerEffectHostCheck;
import com.github.limingzxc.mitenewera.player.food.NutritionEffectsHostCheck;
import com.github.limingzxc.mitenewera.player.food.OrdinaryFoodHostCheck;
import com.github.limingzxc.mitenewera.player.food.RepresentativeFoodHostCheck;
import com.github.limingzxc.mitenewera.player.food.RepresentativeFoodUse;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridgeHostCheck;
import com.github.limingzxc.mitenewera.player.nutrition.NutritionPersistenceHostCheck;
import com.github.limingzxc.mitenewera.player.progression.DeathExperienceHostCheck;
import com.github.limingzxc.mitenewera.player.progression.ProgressionHostCheck;
import com.github.limingzxc.mitenewera.production.kiln.CopperKiln;
import com.github.limingzxc.mitenewera.production.kiln.CopperKilnHostCheck;
import com.github.limingzxc.mitenewera.production.kiln.KilnBatchHostCheck;
import com.github.limingzxc.mitenewera.production.kiln.KilnContainer;
import com.github.limingzxc.mitenewera.production.kiln.KilnExtractionHostCheck;
import com.github.limingzxc.mitenewera.testing.A01StartupHostCheck;
import com.github.limingzxc.mitenewera.testing.HostRuleTestCommand;
import com.github.limingzxc.mitenewera.testing.HostRuleTestRunner;
import com.github.limingzxc.mitenewera.testing.HostTestAutomation;
import com.github.limingzxc.mitenewera.testing.pair.PairServer;
import com.github.limingzxc.mitenewera.trial.CopperOre;
import com.github.limingzxc.mitenewera.trial.CopperOreExplosionCheck;
import com.github.limingzxc.mitenewera.trial.CopperOreMovementCheck;
import com.github.limingzxc.mitenewera.trial.TrialCamp;
import com.github.limingzxc.mitenewera.world.farm.FarmHostCheck;
import com.github.limingzxc.mitenewera.world.farm.FarmReplayHostCheck;
import com.github.limingzxc.mitenewera.world.farm.WaterBucketHostCheck;
import com.github.limingzxc.mitenewera.world.gen.GenerationHostCheck;
import com.github.limingzxc.mitenewera.world.gen.MiteWorldType;
import com.github.limingzxc.mitenewera.world.sleep.SleepHostCheck;
import com.github.limingzxc.mitenewera.world.sleep.SleepPathHostCheck;
import com.github.limingzxc.mitenewera.world.spawn.SpawnHostCheck;
import com.github.limingzxc.mitenewera.world.time.DelayedBlockHostCheck;
import com.github.limingzxc.mitenewera.world.time.WorldClockHostCheck;
import com.github.limingzxc.mitenewera.world.weather.ClimateHostCheck;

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
        if (LaunchMode.trial()) {
            if (id == KilnContainer.GUI_ID) return KilnContainer.open(player, world, x, y, z);
            return id == 1 ? TrialCrafting.container(player, world, x, y, z) : null;
        } else {
            if (id == FurnaceBlock.GUI && world.getTileEntity(x, y, z) instanceof SurvivalFurnace)
                return new FurnaceMenu(player.inventory, (SurvivalFurnace) world.getTileEntity(x, y, z));
            if (id == ToolBench.GUI && world.getBlock(x, y, z) == EarlyContent.BENCH)
                return new ToolBench.Menu(player.inventory, world, x, y, z);
            return null;
        }
    }

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        return null;
    }

    public void preInit(FMLPreInitializationEvent event) {
        MiteNewEra.LOG.info("{} {} initializing", MiteNewEra.NAME, Tags.VERSION);
        R196ContentItems.register();
        if (LaunchMode.trial()) {
            GameRegistry.registerItem(new CopperPickaxeItem(), CopperPickaxeItem.REGISTRY_NAME);
            GameRegistry.registerBlock(CopperOre.BLOCK, "copper_ore");
            MiteWorldType.register();
            OreBlocks.register();
            CopperKiln.register(Item.getItemFromBlock(CopperOre.BLOCK));
            TrialCrafting.register();
            Item.getItemFromBlock(Blocks.gravel)
                .setHasSubtypes(true);
        } else {
            EarlyContent.register();
            GameRegistry.registerWorldGenerator(new com.github.limingzxc.mitenewera.world.ore.EarlyDeposits(), 0);
            EarlyCraftingItems.bind();
            R196GravelItemContent.configure();
        }
        HighDurabilityTestItems.registerIfEnabled();
    }

    public void init(FMLInitializationEvent event) {
        NetworkRegistry.INSTANCE.registerGuiHandler(MiteNewEra.INSTANCE, this);
        if (LaunchMode.trial()) {
            MinecraftForge.EVENT_BUS.register(new CopperToolEvents());
            MinecraftForge.EVENT_BUS.register(new SurvivalHarvestEvents());
            MinecraftForge.EVENT_BUS.register(new RepresentativeFoodUse());
            TrialCamp.registerIfEnabled();
            CopperWearHostCheck check = new CopperWearHostCheck();
            if (Boolean.getBoolean("mitenewera.enableHostTests")) MinecraftForge.EVENT_BUS.register(check);
            HostRuleTestRunner.register(check);
            HostRuleTestRunner.register(new CopperWearHostCheck.InstantMiningCheck());
        } else {
            FMLCommonHandler.instance()
                .bus()
                .register(new TimedCrafting.Ticks());
            FMLCommonHandler.instance()
                .bus()
                .register(new com.github.limingzxc.mitenewera.player.action.GroundMovementBridge.Continuous());
        }
        PlayerStateModule.registerCommon();
        PlayerStateNetwork.registerServerHandlers();
        HostRuleTestRunner.register(new A01StartupHostCheck());
        HostRuleTestRunner.register(new VanillaRepairHostCheck());
        HostRuleTestRunner.register(new R196ContentItemsHostCheck());
        HostRuleTestRunner.register(new FurnaceOutputPickupHostCheck());
        HostRuleTestRunner.register(new ProgressionHostCheck());
        HostRuleTestRunner.register(new WorldClockHostCheck());
        HostRuleTestRunner.register(new PlayerCloneHostCheck());
        HostRuleTestRunner.register(new PlayerStateLoadHostCheck());
        HostRuleTestRunner.register(new NutritionPersistenceHostCheck());
        HostRuleTestRunner.register(new FoodStatsBridgeHostCheck());
        HostRuleTestRunner.register(new HarvestHostCheck());
        if (LaunchMode.trial()) registerTrialChecks();
        else registerSurvivalChecks();
    }

    private static void registerTrialChecks() {
        HostRuleTestRunner.register(new CopperPickaxeRepairAdapterHostCheck());
        HostRuleTestRunner.register(new GravelMaterialRegistrationCheck());
        HostRuleTestRunner.register(new GravelItemHostCheck());
        HostRuleTestRunner.register(new GravelDropHostCheck());
        HostRuleTestRunner.register(new TallGrassHostCheck());
        HostRuleTestRunner.register(new DeathExperienceHostCheck());
        if (Boolean.getBoolean("mitenewera.runHostTests")) {
            HostRuleTestRunner.register(new OreHardnessHostCheck());
            HostRuleTestRunner.register(new LayeredHardnessHostCheck());
            HostRuleTestRunner.register(new CopperWearHostCheck.OreWearCheck());
            HostRuleTestRunner.register(new MaterialRegistrationCheck());
            HostRuleTestRunner.register(new InstantMetalHostCheck());
            HostRuleTestRunner.register(new MaterialCraftingHostCheck());
            HostRuleTestRunner.register(new CopperIngotHostCheck());
            HostRuleTestRunner.register(new AnvilWearNbtHostCheck());
            HostRuleTestRunner.register(new CopperRepairHostCheck());
            HostRuleTestRunner.register(new CopperOreMovementCheck());
            HostRuleTestRunner.register(new CopperOreExplosionCheck());
            HostRuleTestRunner.register(new ClimateHostCheck());
            HostRuleTestRunner.register(new GenerationHostCheck());
            HostRuleTestRunner.register(new SpawnHostCheck());
            HostRuleTestRunner.register(new GhoulHostCheck());
            HostRuleTestRunner.register(new SleepHostCheck());
            HostRuleTestRunner.register(new SleepPathHostCheck());
            HostRuleTestRunner.register(new DelayedBlockHostCheck());
            HostRuleTestRunner.register(new FarmReplayHostCheck());
            HostRuleTestRunner.register(new FarmHostCheck());
            HostRuleTestRunner.register(new WaterBucketHostCheck());
        }
        HostRuleTestRunner.register(new MiningCostHostCheck());
        HostRuleTestRunner.register(new MovementCostHostCheck());
        HostRuleTestRunner.register(new MovementEnergyHostCheck());
        HostRuleTestRunner.register(new JumpCostHostCheck());
        HostRuleTestRunner.register(new PlacementCostHostCheck());
        HostRuleTestRunner.register(new RowingCostHostCheck());
        HostRuleTestRunner.register(new RepresentativeFoodHostCheck());
        HostRuleTestRunner.register(new RepresentativeFoodHostCheck.CookedBeef());
        HostRuleTestRunner.register(new RepresentativeFoodHostCheck.WheatSeeds());
        HostRuleTestRunner.register(new RepresentativeFoodHostCheck.MushroomStew());
        HostRuleTestRunner.register(new NutritionEffectsHostCheck());
        HostRuleTestRunner.register(new PlayerEffectHostCheck());
        HostRuleTestRunner.register(new AbsorptionHostCheck());
        HostRuleTestRunner.register(new CopperKilnHostCheck());
        HostRuleTestRunner.register(new KilnBatchHostCheck());
        HostRuleTestRunner.register(new KilnExtractionHostCheck());
        HostRuleTestRunner.register(new CopperBypassHostCheck());
        HostRuleTestRunner.register(new WoodBypassHostCheck());
        HostRuleTestRunner.register(new StickBypassHostCheck());
        HostRuleTestRunner.register(new TrialCraftingHostCheck());
        HostRuleTestRunner.register(new TimedPlanksHostCheck());
        HostRuleTestRunner.register(new TimedSticksHostCheck());
        HostRuleTestRunner.register(new TrialRepairHostCheck());
        HostRuleTestRunner.register(new CopperOre.Check());
        HostRuleTestRunner.register(new CombatHostCheck());
        HostRuleTestRunner.register(new CombatCostHostCheck());
    }

    private static void registerSurvivalChecks() {
        HostRuleTestRunner.register(new R196GravelMaterialItemsHostCheck());
        HostRuleTestRunner.register(new GravelItemMetadataHostCheck());
        HostRuleTestRunner.register(new GravelHarvestHostCheck());
        HostRuleTestRunner.register(new CowHideHostCheck());
        HostRuleTestRunner.register(new PlayerEnergyMovementHostCheck());
        HostRuleTestRunner.register(new OrdinaryFoodHostCheck());
        HostRuleTestRunner.register(new GroundMovementHostCheck());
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
        MovementCostBridge.serverStarting(event.getServer());
        CopperWear.serverStarting(event.getServer());
        if (Boolean.getBoolean("mitenewera.enableHostTests")) {
            event.registerServerCommand(new HostRuleTestCommand());
        }
        HighDurabilityTestItems.registerCommand(event);
    }

    public void serverStarted() {
        com.github.limingzxc.mitenewera.combat.GhoulPair.registerServer();
        PairServer.registerIfEnabled();
        HostTestAutomation.runIfEnabled();
    }

    public void serverStopped() {
        MovementCostBridge.serverStopped();
        CopperWear.serverStopped();
        PlayerStateModule.resetServerState();
    }
}
