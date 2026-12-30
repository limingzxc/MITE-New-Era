package com.github.limingzxc.mitenewera.economy;

import java.util.Optional;

import com.github.limingzxc.mitenewera.economy.CoinMintingRules.Coin;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules.ExperienceChange;

/** One non-creative minting batch (ECON-001) and its projected progression (SURV-002..004). */
public final class CoinMintingSettlement {

    private final int spentXp;
    private final ExperienceChange experienceChange;

    private CoinMintingSettlement(int spentXp, ExperienceChange experienceChange) {
        this.spentXp = spentXp;
        this.experienceChange = experienceChange;
    }

    /** Insufficient funds yield no settlement. The projection already includes the full debit. */
    public static Optional<CoinMintingSettlement> settle(Coin coin, int quantity, int rawXp, float health,
        int satiation, int nutrition) {
        CoinMintingRules.Result payment = CoinMintingRules.spend(coin, quantity, rawXp);
        if (!payment.isAffordable()) {
            return Optional.empty();
        }
        int spentXp = payment.getSpentXp();
        ExperienceChange change = ProgressionRules
            .changeExperience(rawXp, -spentXp, false, health, satiation, nutrition);
        return Optional.of(new CoinMintingSettlement(spentXp, change));
    }

    public int getSpentXp() {
        return spentXp;
    }

    public ExperienceChange getExperienceChange() {
        return experienceChange;
    }
}
