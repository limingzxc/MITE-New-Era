package com.github.limingzxc.mitenewera.testing.pair;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

/** PC-010/020/021/022. Fixed schema-2 expectations independent of clone and serialization code under test. */
public final class PairState {

    enum Life {
        INITIAL,
        HIGH,
        RESPAWNED,
        RECOVERED
    }

    private PairState() {}

    public static void seed(EntityPlayer player, boolean a) {
        PlayerState state = PlayerStateModule.get(player);
        if (!(player instanceof EntityPlayerMP) || !named(player, a) || state == null || state.getOwner() != player) {
            throw new IllegalStateException("Expected an attached server fixture player " + describe(player));
        }
        state.readFromNBT(vector(a, Life.INITIAL));
        ProgressionBridge.projectVanillaFields(player, state);
    }

    static boolean matches(EntityPlayer player, boolean a, Life life) {
        PlayerState state = PlayerStateModule.get(player);
        if (state == null || state.getOwner() != player || !named(player, a) || !matchesState(state, a, life)) {
            return false;
        }
        if (a && life == Life.HIGH) {
            return player.experienceTotal == 32768 && player.experienceLevel == 79 && player.experience == 378 / 810f;
        }
        int level = a ? (life == Life.RESPAWNED ? -1 : 0) : 5;
        float bar = a ? (life == Life.RECOVERED ? .25f : .95f) : 0;
        return player.experienceTotal == state.getRawXp() && player.experienceLevel == level
            && player.experience == bar;
    }

    private static boolean named(EntityPlayer player, boolean a) {
        return (a ? "MNEA" : "MNEB").equals(player.getCommandSenderName());
    }

    public static String describe(EntityPlayer player) {
        if (player == null) return "no player";
        PlayerState state = PlayerStateModule.get(player);
        String who = player.getCommandSenderName() + " id=" + player.getEntityId() + " dim=" + player.dimension;
        if (state == null) return who + " missing property";
        String projection = " xp=" + player.experienceTotal + " level=" + player.experienceLevel;
        projection += " bar=" + player.experience;
        return who + projection + " bound=" + (state.getOwner() == player) + " state=" + state.toNBT();
    }

    static boolean matchesState(PlayerState state, boolean a, Life life) {
        NBTTagCompound expected = vector(a, life);
        NBTTagCompound saved = new NBTTagCompound();
        state.saveNBTData(saved);
        return expected.equals(saved.getCompoundTag(PlayerState.NBT_KEY)) && expected.equals(state.toNBT());
    }

    static NBTTagCompound vector(boolean a, Life life) {
        // Only A dies. B must keep its own original values throughout every transition.
        boolean reset = a && (life == Life.RESPAWNED || life == Life.RECOVERED);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("schemaVersion", 2);
        tag.setInteger("rawXp", reset ? (life == Life.RECOVERED ? 5 : -1) : a ? (life == Life.HIGH ? 32768 : 19) : 200);
        tag.setInteger("satiation", reset ? 6 : a ? 4 : 5);
        tag.setInteger("nutrition", reset ? 6 : a ? 2 : 3);
        tag.setFloat("hunger", reset ? 0 : a ? 3.9f : 2.5f);
        tag.setFloat("nutritionOnlyHunger", reset ? 0 : a ? 1.25f : .75f);
        tag.setFloat("healProgress", reset ? 0 : a ? .8f : .25f);
        tag.setFloat("starveProgress", reset ? 0 : a ? .3f : .5f);
        tag.setInteger("protein", a ? 0 : 64000);
        tag.setInteger("essentialFat", a ? 1234 : 54321);
        tag.setInteger("phytonutrients", a ? 96000 : 8910);
        tag.setInteger("insulinResistance", a ? 95999 : 47999);
        tag.setInteger("resistanceTier", a ? 2 : 1);
        tag.setLong("lastSkillLearningDay", a ? 123456789L : 4294967305L);
        NBTTagList skills = new NBTTagList();
        if (a) {
            addSkill(skills, "mining");
            addSkill(skills, "combat");
        } else {
            addSkill(skills, "smithing");
        }
        tag.setTag("skillIds", skills);
        return tag;
    }

    private static void addSkill(NBTTagList skills, String id) {
        NBTTagCompound entry = new NBTTagCompound();
        entry.setString("id", id);
        skills.appendTag(entry);
    }
}
