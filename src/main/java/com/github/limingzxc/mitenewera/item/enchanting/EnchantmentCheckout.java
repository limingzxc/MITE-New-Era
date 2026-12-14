package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.Optional;

import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules;
import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Branch;
import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Decision;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.Quotes;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.TableType;

/** G02-10 / ADV-002 and ADV-003. Connects one immutable quote set to the existing payment decision. */
public final class EnchantmentCheckout {

    private final Quotes quotes;
    private final ItemKind itemKind;

    public EnchantmentCheckout(int reachableShelves, TableType table, ItemKind item, int enchantability,
        double firstOffset, double secondOffset) {
        quotes = EnchantmentQuoteRules.quote(reachableShelves, table, item, enchantability, firstOffset, secondOffset);
        itemKind = item;
    }

    public Quotes getQuotes() {
        return quotes;
    }

    /**
     * Selects tier 1, 2, or 3 from the captured quote set and delegates payment to G02-05.
     * An invalid tier or nonpositive quote produces no payment decision.
     */
    public Optional<Decision> decide(int selectedTier, int rawXp, boolean creative, boolean hasEnchantments) {
        int quote = selectedQuote(selectedTier);
        if (quote <= 0) return Optional.empty();

        return Optional.of(EnchantPaymentRules.decide(quote, rawXp, creative, branch(hasEnchantments)));
    }

    private Branch branch(boolean hasEnchantments) {
        switch (itemKind) {
            case WATER_BOTTLE:
                return Branch.WATER_BOTTLE;
            case UNENCHANTED_GOLDEN_APPLE:
                return Branch.NORMAL_GOLDEN_APPLE;
            case REGULAR:
                return hasEnchantments ? Branch.ORDINARY_NONEMPTY : Branch.ORDINARY_EMPTY;
            default:
                throw new IllegalStateException("Unknown quoted item kind: " + itemKind);
        }
    }

    private int selectedQuote(int selectedTier) {
        switch (selectedTier) {
            case 1:
                return quotes.getFirst();
            case 2:
                return quotes.getSecond();
            case 3:
                return quotes.getThird();
            default:
                return 0;
        }
    }
}
