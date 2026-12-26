package com.github.limingzxc.mitenewera.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.progression.DeathExperience;

public class DeathRecordTest {

    @Test
    public void disconnectedPlayerKeepsOnePendingDecisionAndFrozenDebt() {
        PlayerState original = new PlayerState();
        original.changeExperience(19, false, 6);
        original.recordDeath("MNEA");
        original.changeExperience(1, false, 0);
        original.recordDeath("MNEB");
        NBTTagCompound disk = new NBTTagCompound();
        original.saveNBTData(disk);
        PlayerState restored = new PlayerState();
        restored.loadNBTData(disk);
        assertEquals(20, restored.getRawXp());
        DeathExperience death = restored.getDeath();
        assertEquals("MNEA", death.owner());
        assertEquals(19, death.deathXp());
        assertFalse(death.settled());
        assertEquals(
            6,
            death.settle(20, true, true, false, true, false)
                .remaining());
        restored.saveNBTData(disk);
        PlayerState again = new PlayerState();
        again.loadNBTData(disk);
        assertTrue(
            again.getDeath()
                .settled());
        assertNull(
            again.getDeath()
                .settle(20, true, true, false, true, false));
        PlayerState clone = new PlayerState();
        clone.copyForClone(again, PlayerState.CloneKind.DEATH);
        assertEquals(-1, clone.getRawXp());
        assertNull(clone.getDeath());
        clone.saveNBTData(disk);
        assertFalse(disk.hasKey("mitenewera.death_experience"));
    }

    @Test
    public void rejectMalformedDeathRecordBeforeAuthoritativeLoad() {
        for (String field : new String[] { "owner", "xp", "settled", "state" }) {
            PlayerState saved = new PlayerState();
            saved.recordDeath("MNEA");
            NBTTagCompound disk = new NBTTagCompound();
            saved.saveNBTData(disk);
            NBTTagCompound record = disk.getCompoundTag("mitenewera.death_experience");
            if (field.equals("owner")) record.setString("owner", "");
            if (field.equals("xp")) record.setInteger("xp", -801);
            if (field.equals("settled")) record.setByte("settled", (byte) 2);
            if (field.equals("state")) disk.removeTag(PlayerState.NBT_KEY);
            PlayerState target = new PlayerState();
            assertThrows(IllegalStateException.class, () -> target.preflightEntityLoad(disk));
            assertThrows(IllegalStateException.class, target::getDeath);
        }
    }

    @Test
    public void absentOwnershipAllowsOrdinaryOrbsButMalformedOwnershipDoesNot() {
        assertTrue(DeathExperience.canPickUp(null, "MNEB", true, true, 0, 0));
        assertFalse(DeathExperience.canPickUp(null, "MNEB", true, false, 0, 0));
        assertFalse(DeathExperience.canPickUp("", "MNEB", true, true, 0, 0));
    }
}
