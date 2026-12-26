package com.github.limingzxc.mitenewera.client.crafting;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Properties;

import javax.imageio.ImageIO;

import org.junit.Test;

import com.github.limingzxc.mitenewera.client.crafting.TrialWorkbenchGui.Guide;
import com.github.limingzxc.mitenewera.crafting.trial.TrialRecipe;

public class TrialWorkbenchGuiTest {

    @Test
    public void bothLanguagesExplainGridCraftingAndLeftClickCancellation() throws IOException {
        for (String locale : Arrays.asList("zh_CN", "en_US")) {
            boolean chinese = locale.equals("zh_CN");
            Properties text = new Properties();
            String path = "/assets/mitenewera/lang/" + locale + ".lang";
            try (InputStream input = getClass().getResourceAsStream(path)) {
                assertNotNull(path, input);
                text.load(new InputStreamReader(input, StandardCharsets.UTF_8));
            }
            String sign = text.getProperty("mne.camp.work", "");
            String repair = text.getProperty("mne.craft.next2", "");
            assertTrue(locale, repair.contains(chinese ? "分格合并" : "separate copper bench slots"));
            assertTrue(locale, repair.contains(chinese ? "无附魔" : "without enchantments"));
            assertTrue(locale, sign.contains(chinese ? "九宫格" : "grid"));
            assertTrue(locale, sign.contains(chinese ? "可持物" : "holding"));
            assertFalse(
                locale,
                text.getProperty("mne.guide.start")
                    .contains(chinese ? "清空" : "Clear"));
            assertFalse(
                locale,
                text.getProperty("mne.guide.bench", "")
                    .isEmpty());
            assertTrue(
                locale,
                text.getProperty("mne.craft.bench", "")
                    .contains("%s"));
            for (String key : Arrays.asList("mne.camp.work", "mne.guide.start", "mne.craft.start")) {
                String hint = text.getProperty(key, "")
                    .toLowerCase(Locale.ROOT);
                assertTrue(locale + " " + key, hint.contains(chinese ? "左击" : "left-click"));
            }
            String start = String.format(Locale.ROOT, text.getProperty("mne.craft.start"), "FLINT", 50);
            assertTrue(locale, start.contains("FLINT") && start.contains("50"));
            assertTrue(locale, start.contains(chinese ? "取消" : "cancel"));
            assertTrue(
                locale,
                text.getProperty("mne.craft.paused", "")
                    .contains(chinese ? "重新开工" : "again"));
            for (TrialRecipe entry : TrialRecipe.TUTORIAL) {
                String key = "mne.craft.next" + entry.recipe.getMatchOrder();
                String hint = text.getProperty(key, "")
                    .toLowerCase(Locale.ROOT);
                assertFalse(locale + " " + key, hint.isEmpty() || hint.contains(chinese ? "右击" : "right-click"));
            }
        }
    }

    @Test
    public void eachStationOnlyShowsItsOwnRecipePages() {
        assertEquals(
            Arrays.asList(
                TrialRecipe.FLINT,
                TrialRecipe.SINEW,
                TrialRecipe.KNIFE,
                TrialRecipe.FLINT_BENCH,
                TrialRecipe.STICKS),
            Guide.pages("trial_station")
                .subList(0, 5));
        assertEquals(
            Arrays.asList(
                TrialRecipe.PLANKS,
                TrialRecipe.COPPER_BENCH,
                TrialRecipe.SPRUCE_PLANKS,
                TrialRecipe.BIRCH_PLANKS,
                TrialRecipe.JUNGLE_PLANKS),
            Guide.pages("flint_bench")
                .subList(0, 5));
        assertEquals(
            TrialRecipe.PICKAXE,
            Guide.pages("copper_bench")
                .get(0));
        HashSet<TrialRecipe> seen = new HashSet<>();
        for (String bench : new String[] { "trial_station", "flint_bench", "copper_bench", "silver_bench", "gold_bench",
            "iron_bench", "ancient_metal_bench", "mithril_bench", "adamantium_bench" }) {
            assertFalse(
                bench,
                Guide.pages(bench)
                    .isEmpty());
            for (TrialRecipe entry : Guide.pages(bench)) {
                assertEquals(bench, entry.benchId());
                assertTrue(seen.add(entry));
            }
        }
        assertEquals(new HashSet<>(TrialRecipe.ALL), seen);
        assertTrue(
            Guide.pages("unknown")
                .isEmpty());
    }

    @Test
    public void additionalFlintPagesShowMatchingLogAndPlankSubtypes() {
        for (int wood = 1; wood <= 3; wood++) {
            TrialRecipe page = Guide.pages("flint_bench")
                .get(wood + 1);
            assertEquals(
                "item:log",
                Guide.cell(page, 0)
                    .getItemId());
            assertEquals(
                wood,
                Guide.cell(page, 0)
                    .getSubtype());
            assertEquals("planks", page.result);
            assertEquals(wood, page.outputSubtype);
            for (int i = 1; i < 9; i++) assertNull(Guide.cell(page, i));
        }
    }

    @Test
    public void narrowPatternsKeepRowsAndEmptySlotsInTheThreeByThreeGuide() {
        assertEquals(
            "item:flint",
            Guide.cell(TrialRecipe.KNIFE, 0)
                .getItemId());
        assertEquals(
            "item:sinew",
            Guide.cell(TrialRecipe.KNIFE, 1)
                .getItemId());
        assertEquals(
            "item:stick",
            Guide.cell(TrialRecipe.KNIFE, 3)
                .getItemId());
        for (int slot : new int[] { 2, 4, 5, 6, 7, 8 }) assertNull(Guide.cell(TrialRecipe.KNIFE, slot));
        assertEquals(
            "item:log",
            Guide.cell(TrialRecipe.FLINT_BENCH, 3)
                .getItemId());
        assertEquals(
            "item:stick",
            Guide.cell(TrialRecipe.PICKAXE, 7)
                .getItemId());
        assertNull(Guide.cell(TrialRecipe.PICKAXE, 8));
    }

    @Test
    public void recipeTooltipsStayInsideThePanelAndDoNotOverlap() {
        for (int i = 0; i < 10; i++) {
            int x = Guide.x(i), y = Guide.y(i);
            assertTrue(x >= 180 && x + 16 <= 312 && y >= 22 && y + 16 <= 76);
            assertTrue(Guide.contains(i, x, y));
            assertTrue(Guide.contains(i, x + 15, y + 15));
            assertFalse(Guide.contains(i, x + 16, y + 15));
            assertFalse(Guide.contains(i, x + 15, y + 16));
            for (int j = 0; j < 10; j++) {
                if (i != j) assertTrue(Math.abs(x - Guide.x(j)) >= 16 || Math.abs(y - Guide.y(j)) >= 16);
            }
        }
    }

    @Test
    public void tableProgressOverlaysTheSameArrowAsTheFurnace() throws IOException {
        String folder = "/assets/minecraft/textures/gui/container/";
        BufferedImage table = ImageIO.read(getClass().getResource(folder + "crafting_table.png"));
        BufferedImage furnace = ImageIO.read(getClass().getResource(folder + "furnace.png"));
        assertEquals(16, Guide.ARROW_HEIGHT);
        for (int y = 0; y < Guide.ARROW_HEIGHT; y++) {
            for (int x = 0; x < Guide.ARROW_WIDTH; x++) {
                assertEquals(furnace.getRGB(80 + x, 35 + y), table.getRGB(Guide.ARROW_X + x, Guide.ARROW_Y + y));
                assertEquals(furnace.getRGB(177 + x, 14 + y), table.getRGB(Guide.FILL_U + x, Guide.FILL_V + y));
            }
        }
    }

    @Test
    public void progressUsesOnlyServerTicksAndRoundsUpUntilTheLastTick() {
        assertEquals(0, Guide.progress(0, 1));
        assertEquals(0, Guide.progress(200, -1));
        assertEquals(11, Guide.progress(200, 100));
        assertEquals(21, Guide.progress(200, 199));
        assertEquals(22, Guide.progress(200, 201));
        assertEquals(22, Guide.progress(Integer.MAX_VALUE, Integer.MAX_VALUE));
        assertEquals(7, Guide.seconds(137, 0));
        assertEquals(1, Guide.seconds(137, 117));
        assertEquals(1, Guide.seconds(137, 136));
        assertEquals(0, Guide.seconds(137, 137));
        assertEquals(0, Guide.seconds(137, 138));
    }
}
