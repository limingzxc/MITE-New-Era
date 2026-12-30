package com.github.limingzxc.mitenewera.world.ore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreAttemptFlow.Attempt;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreAttemptFlow.ColumnPicker;
import com.github.limingzxc.mitenewera.world.ore.UnderworldOreHeight.Kind;

/** G04-17 / WORLD-014 and WORLD-016. Collects starts for one resource in one underground chunk. */
public final class UnderworldOreBatch {

    private UnderworldOreBatch() {}

    /** The caller binds the picker to the chunk. Hits retain their original budget indices and absolute Y. */
    public static List<Attempt> collect(Resource resource, Kind kind, int offset, Random random, ColumnPicker picker) {
        int budget = resource.underworldBudget(offset)
            .orElse(0);
        List<Attempt> starts = new ArrayList<>();
        for (int index = 0; index < budget; index++) {
            UnderworldOreAttemptFlow.tryOnce(resource, kind, offset, index, random, picker)
                .ifPresent(starts::add);
        }
        return Collections.unmodifiableList(starts);
    }
}
