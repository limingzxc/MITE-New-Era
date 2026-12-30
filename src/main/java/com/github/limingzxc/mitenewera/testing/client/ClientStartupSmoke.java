package com.github.limingzxc.mitenewera.testing.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Paths;
import java.util.Collections;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;
import net.minecraft.world.WorldType;

import org.lwjgl.opengl.Display;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.client.entity.GhoulRenderer;
import com.github.limingzxc.mitenewera.client.hud.FoodHudClientCheck;
import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.content.Metal;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.core.LaunchMode;
import com.github.limingzxc.mitenewera.diagnostics.A01MixinDiagnostics;
import com.github.limingzxc.mitenewera.entity.Ghoul;
import com.github.limingzxc.mitenewera.harvest.drop.GravelHarvestClientCheck;
import com.github.limingzxc.mitenewera.item.damage.CopperPickaxeItem;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostRuleTestRunner;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.HostTestReportWriter;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Explicit smoke run: observe the real display/main menu, preserve evidence, then exit. */
@SideOnly(Side.CLIENT)
public final class ClientStartupSmoke {

    private static final int MAX_STARTUP_TICKS = 1200;
    private static boolean registered;
    private int elapsedTicks;
    private boolean finished;

    private ClientStartupSmoke() {}

    public static synchronized void registerIfEnabled() {
        GhoulPairClient.registerIfEnabled();
        if (!Boolean.getBoolean("mitenewera.runClientSmoke") || registered) return;
        FMLCommonHandler.instance()
            .bus()
            .register(new ClientStartupSmoke());
        registered = true;
    }

    @SubscribeEvent
    public void onClientTick(ClientTickEvent event) {
        if (finished || event.phase != Phase.END) return;
        elapsedTicks++;
        Minecraft minecraft = Minecraft.getMinecraft();
        boolean ready = Display.isCreated() && minecraft.theWorld == null
            && minecraft.currentScreen instanceof GuiMainMenu;
        if (!ready && elapsedTicks < MAX_STARTUP_TICKS) return;
        finished = true;
        HostRuleCheck startup = new HostRuleCheck() {

            @Override
            public String id() {
                return "A01-client-startup";
            }

            @Override
            public void verify(HostTestContext context) {
                if (!ready) {
                    throw new AssertionError(
                        "Client did not reach a created display and main menu without a world within "
                            + MAX_STARTUP_TICKS
                            + " ticks");
                }
                if (!A01MixinDiagnostics.observations()
                    .contains("client-startGame-head")) {
                    throw new AssertionError("Transformed client did not record client-startGame-head");
                }
                if (A01MixinDiagnostics.observations()
                    .contains("server-run-head")) {
                    throw new AssertionError("Main-menu smoke unexpectedly observed a server startup probe");
                }
                for (Metal metal : Metal.values()) verifyMetal(metal);
                verifyMaterialPresentation(R196ContentItems.requireItem("glass_shard"), "minecraft:shards/glass");
                for (String[] presentation : new String[][] { { "flint_fragment", "shards/flint" },
                    { "obsidian_fragment", "shards/obsidian" }, { "emerald_shard", "shards/emerald" },
                    { "diamond_shard", "shards/diamond" }, { "quartz_shard", "shards/quartz" } }) {
                    verifyMaterialPresentation(
                        R196ContentItems.requireItem(presentation[0]),
                        "mitenewera:" + presentation[1]);
                }
                FurnaceOutputPickupClientCheck.verify();
                if (LaunchMode.trial()) {
                    FoodHudClientCheck.verify();
                    verifyCopperTool();
                    verifyGhoulPresentation();
                    MiteNewEra.LOG.info("G03-01 GhoulRenderer, ModelBiped 64x32 and ghoul.png 64x32 verified");
                    verifyWorldGeneration();
                    verifyBench("trial_station", "crafting_table_top", "crafting_table_front", "crafting_table_side");
                    verifyBench(
                        "flint_bench",
                        "crafting_table/flint/top",
                        "crafting_table_front",
                        "crafting_table_side");
                    if (Blocks.gravel.getItemDropped(2, new java.util.Random(0L), 3)
                        != Item.getItemFromBlock(Blocks.gravel)) {
                        throw new AssertionError("C04-02 client still uses the vanilla Fortune III flint lottery");
                    }
                    if (Items.flint.getItemStackLimit() != new Item().getItemStackLimit()
                        || !Item.getItemFromBlock(Blocks.gravel)
                            .getHasSubtypes()
                        || Item.getItemFromBlock(Blocks.gravel)
                            .getMetadata(1) != 0
                        || Item.getItemFromBlock(Blocks.gravel)
                            .getMetadata(2) != 2
                        || Blocks.gravel.damageDropped(1) != 0
                        || Blocks.gravel.damageDropped(2) != 2) {
                        throw new AssertionError("C01-05 client gravel metadata/flint stack contract differs");
                    }
                } else {
                    verifySurvivalTools();
                    PlayerEnergyMovementClientCheck.verify();
                    GravelHarvestClientCheck.verify();
                    CowHideClientCheck.verify();
                    if (Items.flint.getItemStackLimit() != 16 || !Item.getItemFromBlock(Blocks.gravel)
                        .getHasSubtypes()
                        || Item.getItemFromBlock(Blocks.gravel)
                            .getMetadata(1) != 0
                        || Item.getItemFromBlock(Blocks.gravel)
                            .getMetadata(2) != 2
                        || Blocks.gravel.damageDropped(1) != 0
                        || Blocks.gravel.damageDropped(2) != 2) {
                        throw new AssertionError("C01-05 client gravel metadata/flint stack contract differs");
                    }
                }
            }
        };
        HostRuleTestRunner.Report report = HostRuleTestRunner.runChecks(Collections.singletonList(startup), null);
        try {
            HostTestReportWriter.write(
                Paths.get(System.getProperty("mitenewera.clientSmokeReport", "client-smoke-results.xml")),
                report);
            MiteNewEra.LOG.info("MNE client startup smoke: {}/{} passed", report.getPassed(), report.getTotal());
            if (report.getFailed() != 0) {
                MiteNewEra.LOG.error(
                    "Client startup assertion failed",
                    report.getResults()
                        .get(0)
                        .getFailure());
            }
        } catch (IOException failure) {
            throw new IllegalStateException("Could not preserve client-smoke evidence", failure);
        } finally {
            minecraft.shutdown();
        }
    }

    private static void verifyGhoulPresentation() {
        Object renderer = RenderManager.instance.getEntityClassRenderObject(Ghoul.class);
        if (!(renderer instanceof GhoulRenderer)) {
            throw new AssertionError("Ghoul does not have a registered living-entity renderer");
        }
        ModelBiped model = ((GhoulRenderer) renderer).modelBipedMain;
        if (model.textureWidth != 64 || model.textureHeight != 32) {
            throw new AssertionError("Ghoul renderer does not use the 64x32 humanoid texture layout");
        }
        try (InputStream texture = Minecraft.getMinecraft()
            .getResourceManager()
            .getResource(GhoulRenderer.TEXTURE)
            .getInputStream()) {
            BufferedImage image = javax.imageio.ImageIO.read(texture);
            if (image == null || image.getWidth() != 64 || image.getHeight() != 32) {
                throw new AssertionError("Ghoul skin must be a readable 64x32 texture");
            }
        } catch (IOException failure) {
            throw new IllegalStateException("Ghoul skin resource is unavailable", failure);
        }
    }

    private static void verifyWorldGeneration() {
        WorldType type = WorldType.parseWorldType("mitenewera");
        if (type == null || !type.getCanBeCreated() || !StatCollector.canTranslate(type.getTranslateName())) {
            throw new AssertionError("MITE world missing from the world type selector");
        }
        TextureMap atlas = (TextureMap) Minecraft.getMinecraft()
            .getTextureManager()
            .getTexture(TextureMap.locationBlocksTexture);
        for (String id : new String[] { "copper_ore", "silver_ore", "mithril_ore" }) {
            Block ore = GameRegistry.findBlock(MiteNewEra.MODID, id);
            if (ore == null || !StatCollector.canTranslate(ore.getUnlocalizedName() + ".name")
                || ore.getIcon(1, 0) != atlas.getAtlasSprite(id)
                || ore.getIcon(1, 0) == atlas.getAtlasSprite("missingno")) {
                throw new AssertionError("Ore name or sprite missing: " + id);
            }
        }
    }

    private static void verifyMetal(Metal metal) {
        String key = metal.key;
        if (metal != Metal.GOLD && metal != Metal.IRON) {
            String domain = metal == Metal.COPPER ? "mitenewera" : "minecraft";
            verifyMaterialPresentation(R196ContentItems.requireItem(key + "_ingot"), domain + ":ingots/" + key);
            String block = key + "_block";
            verifyBlock(block, block);
        }
        if (metal != Metal.GOLD) {
            String domain = metal == Metal.IRON || metal == Metal.ANCIENT_METAL ? "minecraft" : "mitenewera";
            verifyMaterialPresentation(R196ContentItems.requireItem(key + "_nugget"), domain + ":nuggets/" + key);
        }
        verifyMaterialPresentation(R196ContentItems.requireItem(key + "_chain"), "minecraft:chains/" + key);
        if (LaunchMode.trial()) {
            String folder = "crafting_table/" + key;
            verifyBench(key + "_bench", "crafting_table_top", folder + "/front", folder + "/side");
        }
    }

    private static void verifySurvivalTools() {
        Block bench = GameRegistry.findBlock(MiteNewEra.MODID, "tool_bench");
        if (bench != EarlyContent.BENCH) throw new AssertionError("Missing survival tool bench");
        TextureMap atlas = (TextureMap) Minecraft.getMinecraft()
            .getTextureManager()
            .getTexture(TextureMap.locationBlocksTexture);
        for (int meta = 0; meta <= 4; meta++) {
            ItemStack stack = new ItemStack(bench, 1, meta);
            String key = "tile.mitenewera.tool_bench." + meta + ".name";
            if (!key.equals(stack.getUnlocalizedName() + ".name") || !StatCollector.canTranslate(key)
                || stack.getItem()
                    .getMetadata(meta) != meta) {
                throw new AssertionError("Missing bench subtype or translation: " + key);
            }
            for (int face = 0; face < 6; face++) {
                IIcon expected = atlas
                    .getAtlasSprite(face == 1 ? "minecraft:crafting_table_top" : "minecraft:crafting_table_front");
                if (face == 0 || face == 3 || face == 5) {
                    expected = meta == 4 ? Blocks.stained_hardened_clay.getIcon(face, 1)
                        : Blocks.planks.getIcon(face, meta);
                }
                if (expected == null || bench.getIcon(face, meta) != expected
                    || "missingno".equals(expected.getIconName()))
                    throw new AssertionError("Missing survival bench texture: " + meta + " face " + face);
            }
        }
        Item pick = GameRegistry.findItem(MiteNewEra.MODID, "copper_pickaxe");
        if (pick != EarlyContent.PICK || !StatCollector.canTranslate(pick.getUnlocalizedName() + ".name")
            || pick.getIconFromDamage(0) == null
            || !"minecraft:iron_pickaxe".equals(
                pick.getIconFromDamage(0)
                    .getIconName())
            || pick.getColorFromItemStack(new ItemStack(pick), 0) != 0xff9961) {
            throw new AssertionError("Missing survival copper pickaxe name, sprite or tint");
        }
    }

    private static void verifyBench(String name, String top, String front, String side) {
        verifyBlock(name, "planks_oak", top, front, side, front, side);
    }

    private static void verifyBlock(String name, String... faces) {
        Block block = GameRegistry.findBlock(MiteNewEra.MODID, name);
        if (block == null || !StatCollector.canTranslate(block.getUnlocalizedName() + ".name")) {
            throw new AssertionError("Missing block or translation: " + name);
        }
        TextureMap atlas = (TextureMap) Minecraft.getMinecraft()
            .getTextureManager()
            .getTexture(TextureMap.locationBlocksTexture);
        for (int face = 0; face < 6; face++) {
            String texture = faces.length == 1 ? faces[0] : faces[face];
            IIcon icon = block.getIcon(face, 0);
            IIcon expected = atlas.getAtlasSprite(texture);
            if (icon == null || icon != expected || icon == atlas.getAtlasSprite("missingno")) {
                throw new AssertionError(
                    name + " face "
                        + face
                        + " expected "
                        + texture
                        + ", got "
                        + (icon == null ? "null" : icon.getIconName()));
            }
        }
    }

    private static void verifyCopperTool() {
        Item tool = GameRegistry.findItem(MiteNewEra.MODID, CopperPickaxeItem.REGISTRY_NAME);
        if (!(tool instanceof CopperPickaxeItem) || tool.getCreativeTab() != CreativeTabs.tabTools) {
            throw new AssertionError("Missing copper pickaxe from tools tab");
        }
        IIcon sprite = tool.getIconFromDamage(0);
        if (sprite == null || !"minecraft:tools/copper_pickaxe".equals(sprite.getIconName())) {
            throw new AssertionError("Copper pickaxe sprite did not load");
        }
        ItemStack sample = new ItemStack(tool);
        if (Blocks.coal_ore.getBlockHardness(null, 0, 0, 0) != 1.2f || Blocks.coal_ore.getHarvestLevel(1) != 2
            || Blocks.gold_ore.getBlockHardness(null, 0, 0, 0) != 2.4f
            || tool.getDigSpeed(sample, Blocks.coal_ore, 1) != 7f
            || tool.getDigSpeed(sample, Blocks.gold_ore, 3) != 7f
            || tool.getDigSpeed(sample, Blocks.diamond_ore, 0) != 0f) {
            throw new AssertionError("Client ore hardness or copper mining eligibility differs");
        }
        sample.setItemDamage(2);
        java.util.List<String> tooltip = new java.util.ArrayList<>();
        tool.addInformation(sample, null, tooltip, false);
        if (sample.getMaxStackSize() != 1 || sample.getMaxDamage() != 4800
            || tooltip.size() != 2
            || !tooltip.get(0)
                .contains("4798")
            || !tooltip.get(0)
                .contains("4800")
            || tooltip.get(1)
                .startsWith("tooltip.")
            || tooltip.get(1)
                .isEmpty()
            || !StatCollector.canTranslate(tool.getUnlocalizedName() + ".name")) {
            throw new AssertionError("Copper tool name, wear display or mining notice is missing");
        }
    }

    private static void verifyMaterialPresentation(Item item, String expectedTexture) {
        if (item.getCreativeTab() != CreativeTabs.tabMaterials) {
            throw new AssertionError("Material missing from the creative materials tab: " + item.getUnlocalizedName());
        }
        String key = item.getUnlocalizedName() + ".name";
        if (key.equals(StatCollector.translateToLocal(key))) {
            throw new AssertionError("Material name is missing: " + key);
        }
        IIcon icon = item.getIconFromDamage(0);
        TextureMap atlas = (TextureMap) Minecraft.getMinecraft()
            .getTextureManager()
            .getTexture(TextureMap.locationItemsTexture);
        if (icon == null || !expectedTexture.equals(icon.getIconName())
            || icon != atlas.getAtlasSprite(expectedTexture)
            || icon == atlas.getAtlasSprite("missingno")
            || icon.getIconWidth() <= 0
            || icon.getIconHeight() <= 0) {
            throw new AssertionError("Imported material sprite was not stitched: " + expectedTexture);
        }
    }
}
