package com.github.limingzxc.mitenewera.world.ore;

import java.util.Objects;
import java.util.Optional;
import java.util.Random;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreAttemptFlow.Attempt;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreAttemptFlow.ColumnPicker;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreHeight.Kind;

/** F06-12 / WORLD-014, 016, 017. One eligible Underworld start, before sizing or placement. */
public final class UnderworldVeinStart {

    public enum Block {
        MISSING,
        NON_TARGET,
        TARGET
    }

    /** The caller classifies the block and support at the original column and absolute Y. */
    public interface Facts {

        Block blockAt(Attempt start);

        boolean hasSupportBelow(Attempt start);
    }

    private final Attempt attempt;
    private final UnderworldVeinParameters parameters;

    private UnderworldVeinStart(Attempt attempt, UnderworldVeinParameters parameters) {
        this.attempt = attempt;
        this.parameters = parameters;
    }

    public static Optional<UnderworldVeinStart> tryOnce(Resource resource, Kind kind, int offset, int attemptIndex,
        Random random, ColumnPicker picker, Facts facts) {
        Objects.requireNonNull(facts, "facts");
        Optional<Attempt> candidate = UnderworldOreAttemptFlow
            .tryOnce(resource, kind, offset, attemptIndex, random, picker);
        if (!candidate.isPresent()) return Optional.empty();

        Attempt start = candidate.get();
        if (facts.blockAt(start) != Block.TARGET) return Optional.empty();
        if (start.getResource() == Resource.GRAVEL && !facts.hasSupportBelow(start)) return Optional.empty();

        return UnderworldVeinParameters.lookup(start.getResource(), start.getOffset())
            .map(parameters -> new UnderworldVeinStart(start, parameters));
    }

    public Attempt getAttempt() {
        return attempt;
    }

    public UnderworldVeinParameters getParameters() {
        return parameters;
    }
}
