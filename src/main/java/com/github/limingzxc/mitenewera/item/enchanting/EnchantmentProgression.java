package com.github.limingzxc.mitenewera.item.enchanting;

import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.IntUnaryOperator;
import java.util.function.LongUnaryOperator;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import com.github.limingzxc.mitenewera.item.enchant.EnchantPaymentRules.Decision;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentCheckout.BookDecision;
import com.github.limingzxc.mitenewera.item.enchanting.EnchantmentCheckout.DrawDecision;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules.ExperienceChange;

/**
 * G02-13, G02-36, G02-38. One selection against a caller-owned balance. The projection includes any requested debit.
 */
public final class EnchantmentProgression {

    private final Optional<Decision> payment;
    private final Optional<ExperienceChange> change;

    private EnchantmentProgression(Optional<Decision> payment, Optional<ExperienceChange> change) {
        this.payment = payment;
        this.change = change;
    }

    public static EnchantmentProgression projectNonCreative(EnchantmentCheckout checkout, int selectedTier, int rawXp,
        boolean hasEnchantments, float health, int satiation, int nutrition) {
        Optional<Decision> payment = checkout.decide(selectedTier, rawXp, false, hasEnchantments);
        Optional<ExperienceChange> change = payment
            .flatMap(decision -> projectChange(decision, rawXp, health, satiation, nutrition));
        return new EnchantmentProgression(payment, change);
    }

    /** Non-creative, non-book regular items only. Keep the original draw even when payment is refused. */
    public static <T> Optional<DrawProjection<T>> drawRegular(EnchantmentCheckout checkout, int selectedTier, int rawXp,
        double roll, List<T> candidates, BiPredicate<T, T> conflicts, Predicate<T> applicable,
        ToIntFunction<T> minimumDifficulty, ToIntFunction<T> weight, LongUnaryOperator nextLong, float health,
        int satiation, int nutrition) {
        Optional<DrawDecision<T>> draw = checkout.drawRegular(
            selectedTier,
            rawXp,
            roll,
            candidates,
            conflicts,
            applicable,
            minimumDifficulty,
            weight,
            nextLong);
        return draw.map(result -> {
            Optional<ExperienceChange> change = projectChange(result.getPayment(), rawXp, health, satiation, nutrition);
            return new DrawProjection<>(result, change);
        });
    }

    /** Non-creative ordinary books only. Keep the checkout's payment and conversion request together. */
    public static <T> Optional<BookProjection<T>> drawBook(EnchantmentCheckout checkout, int selectedTier, int rawXp,
        double roll, List<T> candidates, BiPredicate<T, T> conflicts, Predicate<T> applicable,
        ToIntFunction<T> minimumDifficulty, ToIntFunction<T> weight, LongUnaryOperator nextLong,
        IntUnaryOperator drawIndex, float health, int satiation, int nutrition) {
        Optional<BookDecision<T>> draw = checkout.drawBook(
            selectedTier,
            rawXp,
            roll,
            candidates,
            conflicts,
            applicable,
            minimumDifficulty,
            weight,
            nextLong,
            drawIndex);
        return draw.map(result -> {
            Optional<ExperienceChange> change = projectChange(result.getPayment(), rawXp, health, satiation, nutrition);
            return new BookProjection<>(result, change);
        });
    }

    private static Optional<ExperienceChange> projectChange(Decision payment, int rawXp, float health, int satiation,
        int nutrition) {
        int delta = payment.getRequestedRawXpDelta();
        if (delta >= 0) return Optional.empty();
        return Optional.of(ProgressionRules.changeExperience(rawXp, delta, false, health, satiation, nutrition));
    }

    public static final class DrawProjection<T> {

        private final DrawDecision<T> draw;
        private final Optional<ExperienceChange> change;

        private DrawProjection(DrawDecision<T> draw, Optional<ExperienceChange> change) {
            this.draw = draw;
            this.change = change;
        }

        public DrawDecision<T> getDraw() {
            return draw;
        }

        public Optional<ExperienceChange> getChange() {
            return change;
        }
    }

    public static final class BookProjection<T> {

        private final BookDecision<T> draw;
        private final Optional<ExperienceChange> change;

        private BookProjection(BookDecision<T> draw, Optional<ExperienceChange> change) {
            this.draw = draw;
            this.change = change;
        }

        public BookDecision<T> getDraw() {
            return draw;
        }

        public Optional<ExperienceChange> getChange() {
            return change;
        }
    }

    /** A valid offer keeps its decision even when payment was refused. */
    public Optional<Decision> getPayment() {
        return payment;
    }

    public Optional<ExperienceChange> getChange() {
        return change;
    }
}
