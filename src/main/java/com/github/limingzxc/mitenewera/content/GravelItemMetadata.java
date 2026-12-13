package com.github.limingzxc.mitenewera.content;

/** R196 gravel has two item forms; village roads are a world-only state. */
public final class GravelItemMetadata {

    private GravelItemMetadata() {}

    /** Metadata 0/1 become ordinary gravel; only exact metadata 2 denotes nether gravel. */
    public static int itemMetadata(int metadata) {
        return metadata == 2 ? 2 : 0;
    }
}
