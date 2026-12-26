package com.github.limingzxc.mitenewera.content;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.init.Items;
import net.minecraft.item.Item;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;

/** C01-04: exercise the same serialization and transfer paths for every new material. */
public final class GravelMaterialRegistrationCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "C01-04-gravel-material-items";
    }

    @Override
    public void verify(HostTestContext context) throws Exception {
        int hostLimit = new Item().getItemStackLimit();
        if (Items.flint.getItemStackLimit() != hostLimit) {
            throw new AssertionError("Unexpected change to the native flint stack limit");
        }
        Set<Item> identities = new HashSet<>();
        for (String key : new String[] { "silver_nugget", "mithril_nugget", "adamantium_nugget", "flint_fragment",
            "obsidian_fragment", "emerald_shard", "diamond_shard", "quartz_shard" }) {
            Item material = R196ContentItems.requireItem(key);
            if (!identities.add(material)) throw new AssertionError("Shared material identity: " + key);
            R196ContentItemsHostCheck.verifyMaterial(key, material, key.endsWith("_nugget") ? 64 : hostLimit);
        }
    }
}
