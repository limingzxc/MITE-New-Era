package com.github.limingzxc.mitenewera.item.enchant;

import static com.github.limingzxc.mitenewera.item.enchant.AnvilEligibilityRules.Entry.DISENCHANT;
import static com.github.limingzxc.mitenewera.item.enchant.AnvilEligibilityRules.Entry.ENCHANT_FROM_BOOK;
import static com.github.limingzxc.mitenewera.item.enchant.AnvilEligibilityRules.Entry.NONE;
import static com.github.limingzxc.mitenewera.item.enchant.AnvilEligibilityRules.select;
import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import com.github.limingzxc.mitenewera.item.enchant.AnvilEligibilityRules.Entry;
import com.github.limingzxc.mitenewera.item.enchant.AnvilEligibilityRules.SecondItem;
import com.github.limingzxc.mitenewera.item.enchant.AnvilEligibilityRules.Target;

/** ADV-004. Each row specifies the expected entries with an applicable book and with a bottle. */
@RunWith(Parameterized.class)
public class AnvilEligibilityRulesTest {

    @Parameterized.Parameters(name = "{0}")
    public static Object[][] targets() {
        return new Object[][] { { "enchantable, plain", new Target(true, false), ENCHANT_FROM_BOOK, NONE },
            { "enchantable, enchanted", new Target(true, true), NONE, DISENCHANT },
            { "unenchantable, plain", new Target(false, false), NONE, NONE },
            { "unenchantable, enchanted", new Target(false, true), NONE, DISENCHANT }, { "empty", null, NONE, NONE } };
    }

    private final Target target;
    private final Entry withApplicableBook;
    private final Entry withBottle;

    public AnvilEligibilityRulesTest(String name, Target target, Entry withApplicableBook, Entry withBottle) {
        this.target = target;
        this.withApplicableBook = withApplicableBook;
        this.withBottle = withBottle;
    }

    @Test
    public void enchantedBookRequiresAnApplicableEnchantmentAndAnEligibleTarget() {
        assertEquals(withApplicableBook, select(target, SecondItem.ENCHANTED_BOOK, true));
        assertEquals(NONE, select(target, SecondItem.ENCHANTED_BOOK, false));
    }

    @Test
    public void disenchantingBottleDependsOnlyOnExistingEnchantments() {
        assertEquals(withBottle, select(target, SecondItem.DISENCHANTING_BOTTLE, false));
        assertEquals(withBottle, select(target, SecondItem.DISENCHANTING_BOTTLE, true));
    }

    @Test
    public void otherItemsIncludingEnchantedEquipmentCannotOpenEitherEntry() {
        assertEquals(NONE, select(target, SecondItem.OTHER, false));
        assertEquals(NONE, select(target, SecondItem.OTHER, true));
    }

    @Test
    public void missingSecondItemCannotOpenEitherEntry() {
        assertEquals(NONE, select(target, null, false));
        assertEquals(NONE, select(target, null, true));
    }
}
