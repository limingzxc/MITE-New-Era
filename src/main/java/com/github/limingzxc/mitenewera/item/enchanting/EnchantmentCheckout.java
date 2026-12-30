package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.IntUnaryOperator;
import java.util.function.LongUnaryOperator;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules;
import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Branch;
import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Decision;
import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Outcome;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.ItemKind;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.Quotes;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentQuoteRules.TableType;

/** G02-10, G02-15, G02-34, G02-37 / ADV-002 and ADV-003. Uses one immutable quote set for selection and payment. */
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

        return Optional.of(payment(quote, rawXp, creative, hasEnchantments));
    }

    /**
     * Non-creative regular items only. The caller supplies the roll and already selected, eligible
     * minimum difficulties in order. Leave the rest of the iterator untouched once the budget stops.
     */
    public Optional<BudgetedDecision> decideRegular(int selectedTier, int rawXp, double roll,
        Iterator<Integer> minimumDifficulties) {
        int quote = selectedQuote(selectedTier);
        if (quote <= 0 || itemKind != ItemKind.REGULAR) return Optional.empty();

        EnchantmentBudget budget = EnchantmentBudget.start(quote, roll);
        while (!budget.isStopped() && minimumDifficulties.hasNext()) {
            budget = budget.charge(minimumDifficulties.next());
        }
        Decision decision = payment(quote, rawXp, false, budget.getEntryCount() > 0);
        return Optional.of(new BudgetedDecision(budget, decision));
    }

    /**
     * Non-creative regular items other than books. The caller supplies stable candidate facts.
     * Resolving the sequence before payment is provisional. Host random consumption is unspecified.
     */
    public <T> Optional<DrawDecision<T>> drawRegular(int selectedTier, int rawXp, double roll, List<T> candidates,
        BiPredicate<T, T> conflicts, Predicate<T> applicable, ToIntFunction<T> minimumDifficulty,
        ToIntFunction<T> weight, LongUnaryOperator nextLong) {
        int quote = selectedQuote(selectedTier);
        if (quote <= 0 || itemKind != ItemKind.REGULAR) return Optional.empty();

        EnchantmentBudget initial = EnchantmentBudget.start(quote, roll);
        EnchantmentSequence<T> sequence = EnchantmentSequence
            .draw(initial, candidates, conflicts, applicable, minimumDifficulty, weight, nextLong);
        Decision decision = payment(
            quote,
            rawXp,
            false,
            !sequence.getSelected()
                .isEmpty());
        return Optional.of(new DrawDecision<>(sequence, decision));
    }

    /**
     * The caller confirms a non-creative ordinary book and supplies candidates with levels already set.
     * Drawing before payment is provisional. Random consumption on insufficient XP remains unspecified.
     */
    public <T> Optional<BookDecision<T>> drawBook(int selectedTier, int rawXp, double roll, List<T> candidates,
        BiPredicate<T, T> conflicts, Predicate<T> applicable, ToIntFunction<T> minimumDifficulty,
        ToIntFunction<T> weight, LongUnaryOperator nextLong, IntUnaryOperator drawIndex) {
        int quote = selectedQuote(selectedTier);
        if (quote <= 0 || itemKind != ItemKind.REGULAR) return Optional.empty();

        EnchantmentBudget initial = EnchantmentBudget.start(quote, roll);
        BookEnchantmentSelection<T> selection = BookEnchantmentSequence
            .draw(initial, candidates, conflicts, applicable, minimumDifficulty, weight, nextLong, drawIndex);
        Decision decision = payment(quote, rawXp, false, selection.requestsEnchantedBook());
        return Optional.of(new BookDecision<>(selection, decision));
    }

    public static final class BookDecision<T> {

        private final Decision payment;
        private final Optional<BookEnchantmentSelection<T>> conversionRequest;

        private BookDecision(BookEnchantmentSelection<T> book, Decision payment) {
            this.payment = payment;
            conversionRequest = payment.getOutcome() == Outcome.ENCHANT_ITEM ? Optional.of(book) : Optional.empty();
        }

        public Decision getPayment() {
            return payment;
        }

        /** Only a successful payment decision authorizes conversion of the book. */
        public Optional<BookEnchantmentSelection<T>> getConversionRequest() {
            return conversionRequest;
        }
    }

    public static final class DrawDecision<T> {

        private final EnchantmentSequence<T> sequence;
        private final Decision payment;

        private DrawDecision(EnchantmentSequence<T> sequence, Decision payment) {
            this.sequence = sequence;
            this.payment = payment;
        }

        public EnchantmentSequence<T> getSequence() {
            return sequence;
        }

        public Decision getPayment() {
            return payment;
        }
    }

    public static final class BudgetedDecision {

        private final EnchantmentBudget budget;
        private final Decision payment;

        private BudgetedDecision(EnchantmentBudget budget, Decision payment) {
            this.budget = budget;
            this.payment = payment;
        }

        public EnchantmentBudget getBudget() {
            return budget;
        }

        public Decision getPayment() {
            return payment;
        }
    }

    private Decision payment(int quote, int rawXp, boolean creative, boolean hasEnchantments) {
        return EnchantPaymentRules.decide(quote, rawXp, creative, branch(hasEnchantments));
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
