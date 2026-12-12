package com.github.limingzxc.mitenewera.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

/** Public persistence boundaries, separate from the non-quarantining codec/parser boundary. */
public class PlayerStatePersistenceTest {

    @Test
    public void validPreflightChecksWithoutOverwritingCurrentState() {
        PlayerState current = progressed(77);
        NBTTagCompound before = current.toNBT();
        current.preflightEntityLoad(envelope(progressed(200).toNBT()));
        assertEquals(before, current.toNBT());
        current.requirePersistenceSafe();
    }

    @Test
    public void absentModTagPreservesNewAndExistingStateAndAllowsSave() {
        for (PlayerState state : new PlayerState[] { PlayerState.createNewPlayer(), progressed(77) }) {
            NBTTagCompound before = state.toNBT();
            state.preflightEntityLoad(new NBTTagCompound());
            state.loadNBTData(new NBTTagCompound());
            NBTTagCompound saved = new NBTTagCompound();
            state.saveNBTData(saved);
            assertEquals(before, saved.getCompoundTag(PlayerState.NBT_KEY));
        }
    }

    @Test
    public void validSchemaTwoLoadsAndSavesEveryOwnedField() {
        NBTTagCompound valid = progressed(200).toNBT();
        valid.setInteger("protein", 12345);
        PlayerState state = PlayerState.createNewPlayer();
        NBTTagCompound root = envelope(valid);
        state.preflightEntityLoad(root);
        state.loadNBTData(root);
        NBTTagCompound saved = new NBTTagCompound();
        state.saveNBTData(saved);
        assertEquals(root, saved);
    }

    @Test
    public void schemaOneStillMigratesOnlyItsUnownedExperienceToZero() {
        NBTTagCompound legacy = progressed(200).toNBT();
        legacy.setInteger("schemaVersion", 1);
        legacy.removeTag("rawXp");
        legacy.setInteger("protein", 12345);
        PlayerState state = progressed(77);
        state.preflightEntityLoad(envelope(legacy));
        assertEquals(77, state.getRawXp());
        state.loadNBTData(envelope(legacy));
        assertEquals(0, state.getRawXp());
        assertEquals(12345, state.getProtein());
        assertEquals(
            2,
            state.toNBT()
                .getInteger("schemaVersion"));
    }

    @Test
    public void everyMalformedEnvelopeQuarantinesTheOwnerAndLeavesInputUntouched() {
        for (NBTTagCompound malformed : malformedEnvelopes()) {
            NBTTagCompound inputBefore = (NBTTagCompound) malformed.copy();
            PlayerState state = progressed(77);
            IllegalStateException failure = assertThrows(
                IllegalStateException.class,
                () -> state.preflightEntityLoad(malformed));
            assertTrue(
                failure.getMessage()
                    .contains("corrupt player state"));
            assertEquals(inputBefore, malformed);
            assertThrows(IllegalStateException.class, state::requirePersistenceSafe);
            assertThrows(IllegalStateException.class, state::getRawXp);
            assertThrows(IllegalStateException.class, state::toNBT);
        }
    }

    @Test
    public void directExtendedPropertyFailureAlsoBlocksSavingBeforeDestinationChanges() {
        PlayerState state = progressed(77);
        NBTTagCompound malformed = envelope(progressed(200).toNBT());
        malformed.getCompoundTag(PlayerState.NBT_KEY)
            .removeTag("rawXp");
        assertThrows(IllegalArgumentException.class, () -> state.loadNBTData(malformed));
        NBTTagCompound destination = envelope(progressed(200).toNBT());
        destination.setString("sentinel", "keep");
        NBTTagCompound before = (NBTTagCompound) destination.copy();
        assertThrows(IllegalStateException.class, () -> state.saveNBTData(destination));
        assertEquals(before, destination);
    }

    @Test
    public void validOrAbsentRetryCannotClearQuarantineButFreshEntityStateCanRecover() {
        PlayerState rejected = quarantined();
        NBTTagCompound valid = envelope(progressed(200).toNBT());
        assertThrows(IllegalStateException.class, () -> rejected.preflightEntityLoad(valid));
        assertThrows(IllegalStateException.class, () -> rejected.preflightEntityLoad(new NBTTagCompound()));
        assertThrows(IllegalStateException.class, () -> rejected.loadNBTData(valid));
        assertThrows(
            IllegalStateException.class,
            () -> rejected.readFromNBT(valid.getCompoundTag(PlayerState.NBT_KEY)));
        PlayerState recovered = PlayerState.createNewPlayer();
        recovered.preflightEntityLoad(valid);
        recovered.loadNBTData(valid);
        assertEquals(200, recovered.getRawXp());
        recovered.toNBT();
    }

    @Test
    public void rejectedOwnerRefusesGameplayWritesBeforeChangingFields() {
        PlayerState rejected = quarantined();
        int before = rejected.getProtein();
        assertThrows(IllegalStateException.class, () -> rejected.changeExperience(1, false, 6));
        assertThrows(IllegalStateException.class, () -> rejected.setFoodState(1, 2, 0, 0, 0, 0));
        assertThrows(IllegalStateException.class, () -> rejected.setLongTermNutrition(1, 2, 3));
        assertThrows(IllegalStateException.class, () -> rejected.setInsulinResistance(1, 0));
        assertThrows(IllegalStateException.class, () -> rejected.setLastSkillLearningDay(1));
        assertThrows(IllegalStateException.class, () -> rejected.setSkillIds(java.util.Arrays.asList("mining")));
        assertThrows(IllegalStateException.class, () -> rejected.advanceNutritionUpdate(false));
        assertEquals(before, rejected.getProtein());
    }

    @Test
    public void neitherCloneKindCanLaunderAQuarantinedSourceOrDestination() {
        for (PlayerState.CloneKind kind : PlayerState.CloneKind.values()) {
            PlayerState good = progressed(77);
            PlayerState rejected = quarantined();
            assertThrows(IllegalStateException.class, () -> good.copyForClone(rejected, kind));
            assertEquals(160000, good.getProtein());
            assertThrows(IllegalStateException.class, good::toNBT);
            assertThrows(IllegalStateException.class, () -> rejected.copyForClone(good, kind));
            assertThrows(IllegalStateException.class, rejected::toNBT);
        }
    }

    @Test
    public void clonePreflightPropagatesQuarantineWithoutCopyingAnyOwnedFields() {
        PlayerState destination = progressed(77);
        destination.setLongTermNutrition(42, 43, 44);
        assertThrows(IllegalStateException.class, () -> destination.preflightCloneSource(quarantined()));
        assertEquals(42, destination.getProtein());
        assertThrows(IllegalStateException.class, destination::toNBT);
        assertThrows(
            IllegalStateException.class,
            () -> destination.preflightCloneSource(PlayerState.createNewPlayer()));
    }

    @Test
    public void ordinaryParserRejectionRemainsAtomicAndDoesNotQuarantineTheOwner() {
        PlayerState state = progressed(77);
        NBTTagCompound before = state.toNBT();
        NBTTagCompound malformed = progressed(200).toNBT();
        malformed.removeTag("rawXp");
        assertThrows(IllegalArgumentException.class, () -> state.readFromNBT(malformed));
        assertEquals(before, state.toNBT());
        state.requirePersistenceSafe();
    }

    private static PlayerState progressed(int xp) {
        PlayerState state = PlayerState.createNewPlayer();
        state.changeExperience(xp, false, 6);
        return state;
    }

    private static PlayerState quarantined() {
        PlayerState state = progressed(77);
        NBTTagCompound malformed = envelope(progressed(200).toNBT());
        malformed.getCompoundTag(PlayerState.NBT_KEY)
            .removeTag("rawXp");
        assertThrows(IllegalStateException.class, () -> state.preflightEntityLoad(malformed));
        return state;
    }

    private static NBTTagCompound envelope(NBTTagCompound owned) {
        NBTTagCompound root = new NBTTagCompound();
        root.setTag(PlayerState.NBT_KEY, owned);
        return root;
    }

    private static List<NBTTagCompound> malformedEnvelopes() {
        List<NBTTagCompound> result = new ArrayList<>();
        NBTTagCompound wrongEnvelope = new NBTTagCompound();
        wrongEnvelope.setString(PlayerState.NBT_KEY, "not a compound");
        result.add(wrongEnvelope);
        NBTTagCompound missingXp = progressed(200).toNBT();
        missingXp.removeTag("rawXp");
        result.add(envelope(missingXp));
        NBTTagCompound wrongXp = progressed(200).toNBT();
        wrongXp.setString("rawXp", "200");
        result.add(envelope(wrongXp));
        NBTTagCompound lowXp = progressed(200).toNBT();
        lowXp.setInteger("rawXp", -801);
        result.add(envelope(lowXp));
        NBTTagCompound unknownSchema = progressed(200).toNBT();
        unknownSchema.setInteger("schemaVersion", 99);
        result.add(envelope(unknownSchema));
        NBTTagCompound badNutrient = progressed(200).toNBT();
        badNutrient.setInteger("protein", -1);
        result.add(envelope(badNutrient));
        NBTTagCompound badTier = progressed(200).toNBT();
        badTier.setInteger("resistanceTier", 99);
        result.add(envelope(badTier));
        return result;
    }
}
