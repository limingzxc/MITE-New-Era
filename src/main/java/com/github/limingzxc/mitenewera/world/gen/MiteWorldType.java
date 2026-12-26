package com.github.limingzxc.mitenewera.world.gen;

import java.util.EnumSet;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.MapGenBase;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.InitMapGenEvent;
import net.minecraftforge.event.terraingen.OreGenEvent;
import net.minecraftforge.event.terraingen.OreGenEvent.GenerateMinable.EventType;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.registry.GameRegistry;

/** One namespaced save type. Neither old saves nor the flat camp opt into this provider. */
public final class MiteWorldType extends WorldType {

    public static final MiteWorldType INSTANCE = new MiteWorldType();
    static final Block SILVER = new MetalOre("silver_ore");
    static final Block MITHRIL = new MetalOre("mithril_ore");
    private static final EnumSet<EventType> STANDARD = EnumSet.of(
        EventType.DIRT,
        EventType.GRAVEL,
        EventType.COAL,
        EventType.IRON,
        EventType.GOLD,
        EventType.REDSTONE,
        EventType.DIAMOND,
        EventType.LAPIS);

    // InitMapGenEvent carries no world. Scope replacements to this provider's synchronous construction.
    private final ThreadLocal<Boolean> building = new ThreadLocal<>();

    private MiteWorldType() {
        super("mitenewera");
    }

    public static void register() {
        GameRegistry.registerBlock(SILVER, "silver_ore");
        GameRegistry.registerBlock(MITHRIL, "mithril_ore");
        MinecraftForge.TERRAIN_GEN_BUS.register(INSTANCE);
        MinecraftForge.ORE_GEN_BUS.register(INSTANCE);
    }

    @Override
    public IChunkProvider getChunkGenerator(World world, String options) {
        if (!active(world)) return super.getChunkGenerator(world, options);
        building.set(true);
        try {
            return super.getChunkGenerator(world, options);
        } finally {
            building.remove();
        }
    }

    @SubscribeEvent
    public void onMapInit(InitMapGenEvent event) {
        if (!Boolean.TRUE.equals(building.get())) return;
        if (event.type == InitMapGenEvent.EventType.CAVE) event.newGen = new TunnelGenerator();
        if (event.type == InitMapGenEvent.EventType.RAVINE) event.newGen = new DeepTerrain();
    }

    private static boolean active(World world) {
        return world.provider.dimensionId == 0 && world.getWorldInfo()
            .getTerrainType() == INSTANCE;
    }

    static boolean replaces(WorldType type, int dimension, EventType ore) {
        return dimension == 0 && type == INSTANCE && STANDARD.contains(ore);
    }

    @SubscribeEvent
    public void onOre(OreGenEvent.GenerateMinable event) {
        if (replaces(
            event.world.getWorldInfo()
                .getTerrainType(),
            event.world.provider.dimensionId,
            event.type)) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public void populate(OreGenEvent.Pre event) {
        if (!active(event.world)) return;
        VeinGenerator.generate(event.rand, new OverworldField(event.world, event.worldX, event.worldZ));
    }

    private static final class DeepTerrain extends MapGenBase {

        private final RavineGenerator ravines = new RavineGenerator();
        private final CavernGenerator caverns = new CavernGenerator();

        @Override
        public void func_151539_a(IChunkProvider provider, World world, int cx, int cz, Block[] blocks) {
            ravines.func_151539_a(provider, world, cx, cz, blocks);
            caverns.carve(world, cx, cz, blocks);
        }
    }

    private static final class MetalOre extends Block {

        MetalOre(String name) {
            super(Material.rock);
            setBlockName("mitenewera." + name);
            setBlockTextureName(name);
            setCreativeTab(CreativeTabs.tabBlock);
        }
    }
}
