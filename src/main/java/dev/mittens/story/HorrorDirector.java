package dev.mittens.story;

import dev.mittens.Mittens;
import dev.mittens.chess.ChessGame;
import dev.mittens.entity.MittensEntity;
import dev.mittens.entity.MittensEntity.Behaviour;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class HorrorDirector {
    private static final int[] HEIGHT_OFFSETS = {0, 1, -1, 2, -2, 3, -3};
    private final Map<UUID, Schedule> schedules = new HashMap<>();
    private long tick;

    public void tick(MinecraftServer server) {
        if (++tick % 40 != 0) {
            return;
        }
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.isSpectator() || player.isCreative() || !player.isAlive()) {
                continue;
            }
            Schedule schedule = schedules.computeIfAbsent(player.getUuid(),
                    ignored -> new Schedule(tick + 20L * Mittens.config().encounterIntervalSeconds));
            if (tick % 200 == 0) {
                observe(player);
            }
            if (tick >= schedule.next && Mittens.config().ambientEncounters) {
                PlayerJournal.Memory memory = PlayerJournal.get(player).memory(player);
                if (memory.ending.isEmpty() && memory.activeSamples >= 4
                        && player.getWorld().getRegistryKey().equals(World.OVERWORLD)) {
                    boolean staged = trigger(player);
                    schedule.next = tick + (staged ? 20L * (Mittens.config().encounterIntervalSeconds
                            + player.getRandom().nextInt(55)) : 300);
                } else {
                    schedule.next = tick + 300;
                }
            }
        }
    }

    private static void observe(ServerPlayerEntity player) {
        PlayerJournal state = PlayerJournal.get(player);
        PlayerJournal.Memory memory = state.memory(player);
        int previous = memory.activeSamples;
        memory.observe(dimension(player), player.getBlockPos());
        memory.advance();
        if (previous != memory.activeSamples) {
            state.markDirty();
        }
    }

    private static String dimension(ServerPlayerEntity player) {
        return player.getWorld().getRegistryKey().getValue().toString();
    }

    public boolean trigger(ServerPlayerEntity player) {
        PlayerJournal state = PlayerJournal.get(player);
        PlayerJournal.Memory memory = state.memory(player);
        if (!memory.ending.isEmpty()) {
            return false;
        }
        Schedule schedule = schedules.computeIfAbsent(player.getUuid(), ignored -> new Schedule(tick));
        if (schedule.active != null && !schedule.active.isRemoved()) {
            return false;
        }
        ServerWorld world = player.getServerWorld();
        BlockPos familiar = memory.phase >= 3 ? memory.familiarSite(dimension(player), player.getBlockPos()) : null;
        BlockPos location = familiar != null && isSafe(world, familiar) ? familiar : pickLocation(player);
        if (location == null) {
            return false;
        }
        Behaviour behaviour = switch (memory.phase) {
            case 2 -> memory.encounters % 2 == 0 ? Behaviour.TRAIL : Behaviour.STARE;
            case 3 -> familiar == null ? Behaviour.VANISH : Behaviour.STARE;
            default -> Behaviour.STARE;
        };
        MittensEntity kitten = stage(player, location, behaviour);
        if (kitten == null) {
            return false;
        }
        schedule.active = kitten;
        memory.encounters = Math.min(1_000_000, memory.encounters + 1);
        memory.advance();
        state.markDirty();

        if (memory.phase >= 4 && !memory.clue) {
            memory.clue = true;
            ItemStack clue = new ItemStack(Mittens.PAWN);
            if (!player.giveItemStack(clue)) {
                player.dropItem(clue, false);
            }
            say(player, "Keep it. When you are ready, make a table with pale and dark planks.");
            sound(world, location, Mittens.PIECE, 0.6f);
        } else if (memory.phase == 6) {
            say(player, "I saved you a seat. Bring a fish if you'd rather make peace.");
            sound(world, location, Mittens.PIECE, 0.6f);
        } else if (memory.phase >= 5 && memory.encounters % 3 == 0) {
            say(player, "Check.");
            sound(world, location, Mittens.CLOCK, 0.75f);
            world.spawnParticles(ParticleTypes.ASH, location.getX() + 0.5, location.getY() + 0.5,
                    location.getZ() + 0.5, 12, 0.6, 0.5, 0.6, 0.03);
            if (Mittens.config().darkness && world.getLightLevel(player.getBlockPos()) < 9
                    && !player.hasStatusEffect(StatusEffects.DARKNESS)) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 60, 0, true, false));
            }
        } else if (memory.phase >= 4 && memory.encounters % 3 == 1) {
            ItemEntity gift = new ItemEntity(world, location.getX() + 0.5, location.getY() + 0.2,
                    location.getZ() + 0.5, new ItemStack(Items.GOLD_NUGGET, 3));
            gift.setToDefaultPickupDelay();
            world.spawnEntity(gift);
            say(player, "A little gift.");
        } else if (familiar != null && location.equals(familiar)) {
            say(player, "You always come back here.");
            sound(world, location, Mittens.PIECE, 0.45f);
        } else if (memory.phase >= 3 && world.getLightLevel(location) < 6
                && player.getBlockPos().getY() < world.getSeaLevel() - 10) {
            sound(world, location, SoundEvents.BLOCK_WOODEN_DOOR_CLOSE, 0.28f);
        } else if (memory.phase == 2 && memory.encounters % 2 == 0) {
            say(player, "Hi again!");
        } else {
            sound(world, location, SoundEvents.ENTITY_CAT_AMBIENT, 0.45f);
        }
        return true;
    }

    public static boolean summon(ServerPlayerEntity player) {
        BlockPos location = pickLocation(player);
        return location != null && stage(player, location, Behaviour.STARE) != null;
    }

    private static MittensEntity stage(ServerPlayerEntity player, BlockPos location, Behaviour behaviour) {
        ServerWorld world = player.getServerWorld();
        MittensEntity kitten = Mittens.ENTITY.create(world);
        if (kitten == null) {
            return null;
        }
        Vec3d center = Vec3d.ofBottomCenter(location);
        kitten.refreshPositionAndAngles(center.x, center.y, center.z, player.getYaw() + 180, 0);
        kitten.stageFor(player, 20 * 90, behaviour);
        return world.isSpaceEmpty(kitten) && world.spawnEntity(kitten) ? kitten : null;
    }

    private static BlockPos pickLocation(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        BlockPos near = player.getBlockPos();
        double bearing = Math.toRadians(player.getYaw());
        for (int attempt = 0; attempt < 20; attempt++) {
            double theta = bearing + (player.getRandom().nextDouble() - 0.5) * 2.45;
            double radius = 8 + player.getRandom().nextInt(9);
            int x = (int) Math.round(-Math.sin(theta) * radius);
            int z = (int) Math.round(Math.cos(theta) * radius);
            for (int dy : HEIGHT_OFFSETS) {
                BlockPos candidate = near.add(x, dy, z);
                if (isSafe(world, candidate)) {
                    return candidate;
                }
            }
        }
        return null;
    }

    private static boolean isSafe(ServerWorld world, BlockPos pos) {
        if (world.isOutOfHeightLimit(pos.down()) || world.isOutOfHeightLimit(pos.up())
                || !world.getWorldBorder().contains(pos) || !world.isChunkLoaded(pos)) {
            return false;
        }
        return world.isAir(pos) && world.isAir(pos.up())
                && world.getBlockState(pos.down()).isSideSolidFullSquare(world, pos.down(), Direction.UP);
    }

    public static void openChess(ServerPlayerEntity player, int difficulty, boolean story) {
        PlayerJournal.Memory memory = PlayerJournal.get(player).memory(player);
        boolean finale = story && memory.phase >= 6 && memory.ending.isEmpty();
        if (finale) {
            say(player, "Last move. If you'd rather make peace, put down the pieces and offer me a fish.");
        }
        Mittens.matches(player.getServer()).start(player, difficulty, finale);
    }

    public static boolean offerFish(ServerPlayerEntity player) {
        PlayerJournal state = PlayerJournal.get(player);
        PlayerJournal.Memory memory = state.memory(player);
        if (!memory.ending.isEmpty()) {
            return false;
        }
        if (memory.phase >= 6 && memory.trust >= 2) {
            finish(player, state, memory, "The Gambit", "You understand the offer. We can leave it here.");
            return true;
        }
        if (memory.trust >= 3) {
            return false;
        }
        memory.trust++;
        memory.advance();
        state.markDirty();
        say(player, "I'll remember that.");
        sound(player.getServerWorld(), player.getBlockPos(), SoundEvents.ENTITY_CAT_PURR, 0.45f);
        return true;
    }

    public static void matchCompleted(ServerPlayerEntity player, ChessGame game, boolean finale) {
        PlayerJournal state = PlayerJournal.get(player);
        PlayerJournal.Memory memory = state.memory(player);
        if (game.san().size() < 4 || !memory.ending.isEmpty()) {
            return;
        }
        if (finale && game.result() == ChessGame.Result.PLAYER_WIN) {
            finish(player, state, memory, "Checkmate", "I was waiting for a worthy opponent.");
        } else if (finale && game.result() == ChessGame.Result.DRAW) {
            finish(player, state, memory, "Stalemate", "Neither of us can make you stay.");
        } else if (!game.reason().equals("You resigned")) {
            memory.matches = Math.min(1_000_000, memory.matches + 1);
            memory.advance();
            state.markDirty();
            if (finale) {
                say(player, "The board is still here. So am I.");
            }
        }
    }

    private static void finish(ServerPlayerEntity player, PlayerJournal state, PlayerJournal.Memory memory,
                               String ending, String dialogue) {
        memory.phase = 7;
        memory.ending = ending;
        state.markDirty();
        say(player, dialogue);
        player.sendMessage(Text.literal("Mittens • " + ending), false);
        sound(player.getServerWorld(), player.getBlockPos(), Mittens.PIECE, 0.8f);
    }

    public static String status(ServerPlayerEntity player) {
        PlayerJournal.Memory memory = PlayerJournal.get(player).memory(player);
        return "Phase " + memory.phase + " · Trust " + memory.trust + " · Encounters " + memory.encounters
                + " · Matches " + memory.matches + " · Ending " + (memory.ending.isEmpty() ? "pending" : memory.ending);
    }

    public static boolean setPhase(ServerPlayerEntity player, int phase) {
        PlayerJournal state = PlayerJournal.get(player);
        PlayerJournal.Memory memory = state.memory(player);
        if (!memory.ending.isEmpty()) {
            return false;
        }
        memory.phase = Math.clamp(phase, 1, 6);
        state.markDirty();
        return true;
    }

    public void remove(UUID player) {
        Schedule schedule = schedules.remove(player);
        if (schedule != null && schedule.active != null) {
            schedule.active.discard();
        }
    }

    private static void say(ServerPlayerEntity player, String words) {
        player.sendMessage(Text.literal("Mittens: " + words), false);
    }

    private static void sound(ServerWorld world, BlockPos pos, SoundEvent event, float volume) {
        if (Mittens.config().sound) {
            world.playSound(null, pos, event, SoundCategory.NEUTRAL, volume, 0.92f);
        }
    }

    private static final class Schedule {
        private long next;
        private MittensEntity active;

        private Schedule(long next) {
            this.next = next;
        }
    }
}
