package com.github.limingzxc.mitenewera.player;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.SaveHandler;

import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** Real Entity and SaveHandler boundaries on isolated players and an owned temporary save directory. */
public final class PlayerStateLoadHostCheck
    implements com.github.limingzxc.mitenewera.testing.HostRuleTestRunner.AlternateRules {

    private static final String BRIDGE_PROPERTY = "mitenewera.enableProgressionBridge";

    @Override
    public String id() {
        return "A03-03-corrupt-player-state-load";
    }

    @Override
    public void verify(HostTestContext context) throws Exception {
        require(context.getWorld() instanceof WorldServer, "A real server world is required");
        WorldServer world = (WorldServer) context.getWorld();
        String previous = System.getProperty(BRIDGE_PROPERTY);
        try {
            for (boolean enabled : new boolean[] { false, true }) {
                System.setProperty(BRIDGE_PROPERTY, Boolean.toString(enabled));
                verifyValidLoads(world);
                verifyCorruptLoads(world);
            }
            verifyDiskSaveProtection(world);
            verifyNonPlayerIsUnaffected(world);
        } finally {
            if (previous == null) System.clearProperty(BRIDGE_PROPERTY);
            else System.setProperty(BRIDGE_PROPERTY, previous);
        }
    }

    private static void verifyValidLoads(WorldServer world) {
        EntityPlayerMP source = createPlayer(world, UUID.randomUUID());
        PlayerState sourceState = PlayerStateModule.get(source);
        sourceState.changeExperience(200, false, 6);
        sourceState.setLongTermNutrition(12345, 54321, 96000);
        NBTTagCompound root = new NBTTagCompound();
        source.writeToNBT(root);
        EntityPlayerMP restored = createPlayer(world, UUID.randomUUID());
        restored.readFromNBT(root);
        require(
            sourceState.toNBT()
                .equals(
                    PlayerStateModule.get(restored)
                        .toNBT()),
            "Valid schema2 must survive the real Entity boundary");
        NBTTagCompound roundTrip = new NBTTagCompound();
        restored.writeToNBT(roundTrip);
        require(
            root.getCompoundTag(PlayerState.NBT_KEY)
                .equals(roundTrip.getCompoundTag(PlayerState.NBT_KEY)),
            "Valid loaded state must remain saveable");

        NBTTagCompound legacy = (NBTTagCompound) root.copy();
        legacy.getCompoundTag(PlayerState.NBT_KEY)
            .setInteger("schemaVersion", 1);
        legacy.getCompoundTag(PlayerState.NBT_KEY)
            .removeTag("rawXp");
        EntityPlayerMP migrated = createPlayer(world, UUID.randomUUID());
        migrated.readFromNBT(legacy);
        PlayerState migratedState = PlayerStateModule.get(migrated);
        require(
            migratedState.getRawXp() == 0 && migratedState.getProtein() == 12345,
            "Legacy schema1 must preserve its owned fields and explicitly migrate XP to zero");
        NBTTagCompound migratedSave = new NBTTagCompound();
        migrated.writeToNBT(migratedSave);
        require(
            migratedSave.getCompoundTag(PlayerState.NBT_KEY)
                .getInteger("schemaVersion") == 2,
            "Migrated state must save as schema2");

        NBTTagCompound absent = (NBTTagCompound) root.copy();
        absent.removeTag(PlayerState.NBT_KEY);
        EntityPlayerMP newPlayer = createPlayer(world, UUID.randomUUID());
        newPlayer.readFromNBT(absent);
        require(
            PlayerStateModule.get(newPlayer)
                .getRawXp() == 0,
            "A player without owned state must keep legitimate new-player defaults");
        newPlayer.writeToNBT(new NBTTagCompound());
    }

    private static void verifyCorruptLoads(WorldServer world) {
        EntityPlayerMP source = createPlayer(world, UUID.randomUUID());
        PlayerStateModule.get(source)
            .changeExperience(200, false, 6);
        NBTTagCompound valid = new NBTTagCompound();
        source.writeToNBT(valid);
        for (NBTTagCompound malformed : malformedCopies(valid)) {
            EntityPlayerMP target = createPlayer(world, UUID.randomUUID());
            target.experienceTotal = 888;
            target.experienceLevel = 12;
            target.setPosition(1.25, 65, -2.5);
            NBTTagCompound before = (NBTTagCompound) malformed.copy();
            expectRejected(() -> target.readFromNBT(malformed));
            require(
                target.experienceTotal == 888 && target.experienceLevel == 12
                    && target.posX == 1.25
                    && target.posY == 65
                    && target.posZ == -2.5,
                "Preflight rejection must precede vanilla field writes and XP projection");
            require(before.equals(malformed), "Rejected input NBT must not change");
            NBTTagCompound destination = (NBTTagCompound) valid.copy();
            destination.setString("sentinel", "keep");
            NBTTagCompound destinationBefore = (NBTTagCompound) destination.copy();
            expectRejected(() -> target.writeToNBT(destination));
            require(destinationBefore.equals(destination), "Entity save rejection must precede all destination writes");
            expectRejected(() -> target.readFromNBT(valid));
            expectRejected(
                () -> PlayerStateModule.get(target)
                    .toNBT());
            verifyRejectedClones(world, target);
            EntityPlayerMP recovered = createPlayer(world, UUID.randomUUID());
            recovered.readFromNBT(valid);
            require(
                PlayerStateModule.get(recovered)
                    .getRawXp() == 200,
                "A new entity must still recover from the intact snapshot");
        }
    }

    private static void verifyRejectedClones(WorldServer world, EntityPlayerMP source) {
        String previousRule = world.getGameRules()
            .getGameRuleStringValue("keepInventory");
        try {
            for (boolean keepInventory : new boolean[] { false, true }) {
                world.getGameRules()
                    .setOrCreateGameRule("keepInventory", Boolean.toString(keepInventory));
                for (boolean retain : new boolean[] { false, true }) {
                    EntityPlayerMP destination = createPlayer(world, UUID.randomUUID());
                    destination.experienceTotal = 888;
                    destination.experienceLevel = 12;
                    expectRejected(() -> destination.clonePlayer(source, retain));
                    require(
                        destination.experienceTotal == 888 && destination.experienceLevel == 12,
                        "Both real clone kinds must reject before vanilla XP fields change");
                    NBTTagCompound output = new NBTTagCompound();
                    output.setString("sentinel", "keep");
                    NBTTagCompound before = (NBTTagCompound) output.copy();
                    expectRejected(() -> destination.writeToNBT(output));
                    require(before.equals(output), "Caught clone failure must not leave a saveable default owner");
                }
            }
        } finally {
            world.getGameRules()
                .setOrCreateGameRule("keepInventory", previousRule);
        }
    }

    private static void verifyDiskSaveProtection(WorldServer world) throws IOException {
        // Never use the current world's save handler or an actual account's playerdata directory.
        Path root = Files.createTempDirectory("mitenewera-player-state-load-")
            .toRealPath();
        try {
            SaveHandler handler = new SaveHandler(root.toFile(), "fixture", true);
            UUID profile = UUID.randomUUID();
            EntityPlayerMP original = createPlayer(world, profile);
            PlayerStateModule.get(original)
                .changeExperience(200, false, 6);
            handler.writePlayerData(original);
            Path playerFile = root.resolve("fixture/playerdata/" + original.getUniqueID() + ".dat");
            require(Files.isRegularFile(playerFile), "The fixture must first persist valid playerdata");
            NBTTagCompound malformed = new NBTTagCompound();
            original.writeToNBT(malformed);
            malformed.getCompoundTag(PlayerState.NBT_KEY)
                .removeTag("rawXp");
            try (FileOutputStream output = new FileOutputStream(playerFile.toFile())) {
                CompressedStreamTools.writeCompressed(malformed, output);
            }
            byte[] corruptedBytes = Files.readAllBytes(playerFile);
            EntityPlayerMP rejected = createPlayer(world, profile);
            expectRejected(() -> handler.readPlayerData(rejected));
            require(
                Arrays.equals(corruptedBytes, Files.readAllBytes(playerFile)),
                "A failed real SaveHandler read must leave disk bytes intact");
            // Forge catches the save exception; successful return is not evidence of a successful write.
            handler.writePlayerData(rejected);
            require(
                Arrays.equals(corruptedBytes, Files.readAllBytes(playerFile)),
                "A caught load failure must never overwrite disk progress with defaults");
            require(
                !Files.exists(playerFile.resolveSibling(playerFile.getFileName() + ".tmp")),
                "Rejected save must not create a temporary replacement playerdata file");
        } finally {
            // Walk does not follow links; every deleted path must remain within our newly created fixture root.
            try (Stream<Path> paths = Files.walk(root)) {
                Path[] owned = paths.sorted(Comparator.reverseOrder())
                    .toArray(Path[]::new);
                for (Path path : owned) {
                    if (!path.toAbsolutePath()
                        .normalize()
                        .startsWith(root)) {
                        throw new IOException("Refusing cleanup outside the fixture directory");
                    }
                    Files.delete(path);
                }
            }
        }
    }

    private static void verifyNonPlayerIsUnaffected(WorldServer world) {
        EntityPig pig = new EntityPig(world);
        pig.setHealth(7);
        NBTTagCompound saved = new NBTTagCompound();
        pig.writeToNBT(saved);
        saved.setString(PlayerState.NBT_KEY, "ignored on nonplayer");
        EntityPig restored = new EntityPig(world);
        restored.readFromNBT(saved);
        require(
            restored.getHealth() == 7 && PlayerStateModule.get(restored) == null,
            "Player persistence guards must not validate unrelated nonplayer NBT");
    }

    private static List<NBTTagCompound> malformedCopies(NBTTagCompound valid) {
        List<NBTTagCompound> result = new ArrayList<>();
        NBTTagCompound envelope = (NBTTagCompound) valid.copy();
        envelope.setString(PlayerState.NBT_KEY, "invalid");
        result.add(envelope);
        for (int scenario = 0; scenario < 6; scenario++) {
            NBTTagCompound copy = (NBTTagCompound) valid.copy();
            NBTTagCompound state = copy.getCompoundTag(PlayerState.NBT_KEY);
            switch (scenario) {
                case 0:
                    state.removeTag("rawXp");
                    break;
                case 1:
                    state.setString("rawXp", "200");
                    break;
                case 2:
                    state.setInteger("rawXp", -801);
                    break;
                case 3:
                    state.setInteger("schemaVersion", 99);
                    break;
                case 4:
                    state.setInteger("protein", -1);
                    break;
                default:
                    state.setInteger("resistanceTier", 99);
                    break;
            }
            result.add(copy);
        }
        return result;
    }

    private static EntityPlayerMP createPlayer(WorldServer world, UUID profile) {
        return new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(profile, "MNELoadFixture"),
            new ItemInWorldManager(world));
    }

    private static void expectRejected(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException expected) {
            for (Throwable cause = expected; cause != null; cause = cause.getCause()) {
                if (cause.getMessage() != null && cause.getMessage()
                    .contains("MNE rejected corrupt player state")) return;
            }
            throw new AssertionError("Wrong failure while rejecting corrupt player data", expected);
        }
        throw new AssertionError("Corrupt player state unexpectedly completed a load or save");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
