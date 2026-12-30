package com.github.limingzxc.mitenewera.player;

import java.util.Arrays;
import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.IExtendedEntityProperties;

import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** Exercises the real Forge-patched clonePlayer, including its property assignment and health-copy order. */
public final class PlayerCloneHostCheck
    implements com.github.limingzxc.mitenewera.testing.HostRuleTestRunner.AlternateRules {

    private static final String SENTINEL_KEY = "mitenewera.fixture.other_property";

    @Override
    public String id() {
        return "A03-02-real-player-clone";
    }

    @Override
    public void verify(HostTestContext context) {
        require(context.getWorld() instanceof WorldServer, "A real server world is required");
        String previousBridge = System.getProperty(ProgressionBridge.ENABLE_PROPERTY);
        try {
            WorldServer world = (WorldServer) context.getWorld();
            // Both ordinary A03 attachment and the optional B01 capacity path
            // must survive the actual method, not merely a fabricated Clone event.
            for (boolean bridge : new boolean[] { false, true }) {
                System.setProperty(ProgressionBridge.ENABLE_PROPERTY, Boolean.toString(bridge));
                verifyDimensionClone(world, bridge);
                verifyDeathClone(world, bridge, false);
                verifyDeathClone(world, bridge, true);
            }
        } finally {
            if (previousBridge == null) System.clearProperty(ProgressionBridge.ENABLE_PROPERTY);
            else System.setProperty(ProgressionBridge.ENABLE_PROPERTY, previousBridge);
        }
    }

    private static void verifyDimensionClone(WorldServer world, boolean bridge) {
        EntityPlayerMP original = preparedPlayer(world, bridge);
        PlayerState source = PlayerStateModule.get(original);
        NBTTagCompound sourceBefore = source.toNBT();
        SentinelProperty sentinel = new SentinelProperty();
        require(
            SENTINEL_KEY.equals(original.registerExtendedProperties(SENTINEL_KEY, sentinel)),
            "The isolated sentinel property key must be available");
        sentinel.init(original, world);
        EntityPlayerMP clone = createPlayer(world);
        PlayerState initiallyAttached = PlayerStateModule.get(clone);

        clone.clonePlayer(original, true);

        PlayerState target = PlayerStateModule.get(clone);
        require(
            target == initiallyAttached && target != source,
            "clonePlayer(true) must retain the independent destination MITE property");
        require(
            source.getOwner() == original && target.getOwner() == clone,
            "The source and destination MITE property owners must remain distinct");
        require(
            source == PlayerStateModule.get(original) && sourceBefore.equals(source.toNBT()),
            "Cloning must not replace or mutate the source MITE property");
        require(sourceBefore.equals(target.toNBT()), "Dimension clone must copy the complete authoritative state");
        require(
            clone.getHealth() == 8 && original.getHealth() == 8,
            "Copying health before Forge properties must not truncate the source's eight health to six");
        if (bridge) {
            require(
                clone.getMaxHealth() == 8 && clone.experienceTotal == 200 && clone.experienceLevel == 5,
                "Dimension clone must project the preserved raw XP and level capacity");
        }
        require(
            clone.getExtendedProperties(SENTINEL_KEY) == sentinel
                && original.getExtendedProperties(SENTINEL_KEY) == sentinel
                && sentinel.initCount == 2
                && sentinel.lastOwner == clone,
            "Other mods' property identity and vanilla destination init call must remain intact");

        target.changeExperience(-1, false, clone.getHealth());
        target.setSkillIds(Arrays.asList("cloned-only"));
        target.setLongTermNutrition(9, 8, 7);
        require(
            sourceBefore.equals(source.toNBT()) && source.getOwner() == original,
            "Mutating the destination after cloning must not alter source XP, skills, nutrition or owner");
        SentinelProperty destinationOnly = new SentinelProperty();
        require(
            "mitenewera.fixture.after_clone"
                .equals(clone.registerExtendedProperties("mitenewera.fixture.after_clone", destinationOnly)),
            "The destination registry must accept a new property");
        require(
            original.getExtendedProperties("mitenewera.fixture.after_clone") == null,
            "The destination property registry must no longer alias the source map");
    }

    private static void verifyDeathClone(WorldServer world, boolean bridge, boolean keepInventory) {
        String oldRule = world.getGameRules()
            .getGameRuleStringValue("keepInventory");
        world.getGameRules()
            .setOrCreateGameRule("keepInventory", Boolean.toString(keepInventory));
        try {
            if (bridge && !keepInventory) verifyRespawnExperience(world);
            EntityPlayerMP original = preparedPlayer(world, bridge);
            PlayerState source = PlayerStateModule.get(original);
            NBTTagCompound sourceBefore = source.toNBT();
            EntityPlayerMP clone = createPlayer(world);
            PlayerState initialTarget = PlayerStateModule.get(clone);
            // A previously touched target must still receive the documented reset.
            initialTarget.changeExperience(50, false, clone.getHealth());
            initialTarget.setFoodState(1, 2, 2, 3, 4, 5);
            clone.clonePlayer(original, false);
            PlayerState target = PlayerStateModule.get(clone);
            PlayerState expected = PlayerState.createNewPlayer();
            expected.copyForClone(source, PlayerState.CloneKind.DEATH, keepInventory);
            require(
                target == initialTarget && target != source
                    && target.getOwner() == clone
                    && source.getOwner() == original,
                "Death clone must keep independent bound MITE properties");
            require(
                expected.toNBT()
                    .equals(target.toNBT()),
                "Death clone must reset food/progress/raw XP and preserve only current long-term fields");
            require(sourceBefore.equals(source.toNBT()), "Death clone must leave the source authority unchanged");
            if (bridge) {
                require(
                    target.getRawXp() == (keepInventory ? 200 : 0) && clone.experienceTotal == target.getRawXp()
                        && clone.experienceLevel == (keepInventory ? 5 : 0)
                        && clone.experience == 0.0f
                        && clone.getMaxHealth() == (keepInventory ? 8 : 6),
                    "Death clone must project kept XP or the new life after settlement");
            } else {
                require(
                    clone.experienceTotal == (keepInventory ? 200 : 0),
                    "With the bridge disabled, vanilla keepInventory XP behavior must remain unchanged");
            }
        } finally {
            world.getGameRules()
                .setOrCreateGameRule("keepInventory", oldRule);
        }
    }

    private static void verifyRespawnExperience(WorldServer world) {
        // PC-020: input XP, expected XP and level. Exercise the Forge Clone event and both projections.
        int[][] cases = { { 0, -20, -1 }, { 19, -1, -1 }, { 20, 0, 0 }, { 650, 0, 0 }, { -790, -800, -40 } };
        for (int[] sample : cases) {
            EntityPlayerMP original = preparedPlayer(world, true);
            PlayerState source = PlayerStateModule.get(original);
            original.addExperience(sample[0] - source.getRawXp());
            require(source.getRawXp() == sample[0], "Invalid PC-020 source XP");
            EntityPlayerMP clone = createPlayer(world);
            clone.clonePlayer(original, false);
            PlayerState target = PlayerStateModule.get(clone);
            require(
                target.getRawXp() == sample[1] && clone.experienceTotal == sample[1]
                    && clone.experienceLevel == sample[2]
                    && clone.experience == (sample[1] == -1 ? 0.95f : 0f)
                    && clone.getMaxHealth() == 6,
                "Incorrect PC-020 death projection for XP " + sample[0]);
            require(
                target.getSatiation() == 6 && target.getNutrition() == 6
                    && target.getHunger() == 0f
                    && target.getProtein() == 0
                    && target.getSkillIds()
                        .contains("mining")
                    && source.getRawXp() == sample[0],
                "PC-020 must reset food, preserve long-term fields and leave the source XP intact");
            NBTTagCompound saved = new NBTTagCompound();
            clone.writeToNBT(saved);
            EntityPlayerMP reloaded = createPlayer(world);
            reloaded.readFromNBT(saved);
            require(
                target.toNBT()
                    .equals(
                        PlayerStateModule.get(reloaded)
                            .toNBT())
                    && reloaded.experienceTotal == sample[1]
                    && reloaded.experienceLevel == sample[2],
                "Reloading must preserve the settled PC-020 state without charging again");
        }
    }

    private static EntityPlayerMP preparedPlayer(WorldServer world, boolean bridge) {
        EntityPlayerMP player = createPlayer(world);
        PlayerState state = PlayerStateModule.get(player);
        if (bridge) player.addExperience(200);
        else {
            state.changeExperience(200, false, player.getHealth());
            player.experienceTotal = 200;
            player.experienceLevel = 5;
            player.experience = 0;
        }
        player.setHealth(8);
        state.setFoodState(8, 8, 3.9f, 1.25f, .8f, .3f);
        state.setLongTermNutrition(0, 1234, 96000);
        state.setInsulinResistance(95999, 2);
        state.setLastSkillLearningDay(123456789L);
        state.setSkillIds(Arrays.asList("mining", "combat"));
        return player;
    }

    private static EntityPlayerMP createPlayer(WorldServer world) {
        return new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNERealCloneFixture"),
            new ItemInWorldManager(world));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class SentinelProperty implements IExtendedEntityProperties {

        private int initCount;
        private Entity lastOwner;

        @Override
        public void init(Entity entity, World world) {
            initCount++;
            lastOwner = entity;
        }

        @Override
        public void saveNBTData(NBTTagCompound compound) {}

        @Override
        public void loadNBTData(NBTTagCompound compound) {}
    }
}
